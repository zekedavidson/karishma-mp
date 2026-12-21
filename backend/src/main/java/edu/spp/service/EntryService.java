package edu.spp.service;
import edu.spp.model.*;
import edu.spp.repository.DbRepository;
import edu.spp.security.AccessPolicy;
import org.springframework.stereotype.Service;
import java.time.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.function.Supplier;

@Service
public class EntryService {
    private final DbRepository db;private final AccessPolicy access;private final ActorTransactions tx;
    public EntryService(DbRepository d,AccessPolicy a,ActorTransactions t){db=d;access=a;tx=t;}
    private <T> T edit(Actor a,long oid,Supplier<T> work){return tx.run(a,()->{db.lockOffering(oid);access.offering(a,oid,true);return work.get();});}
    public long session(Actor a,long oid,Requests.Session r){return edit(a,oid,()->{checkDate(oid,r.date(),r.weekNo());db.write("session",oid,r.date(),r.weekNo());return db.lastId();});}
    public long assessment(Actor a,long oid,Requests.Assessment r){return edit(a,oid,()->{checkDate(oid,r.dueDate(),r.weekNo());db.write("assessment",oid,r.type(),r.title(),r.maxMarks(),r.weight(),r.dueDate(),r.weekNo());return db.lastId();});}
    private void checkDate(long oid,String date,int week){var o=db.one("offering",oid);LocalDate start=LocalDate.parse(o.get("start_date").toString()),dt=LocalDate.parse(date);if(dt.isBefore(start)||!dt.isBefore(start.plusWeeks(16))||((int)(java.time.temporal.ChronoUnit.DAYS.between(start,dt)/7)+1)!=week)throw new ApiException(400,"INVALID_DATE","Date must fall in the specified week of this term");}
    public void attendance(Actor a,long sid,List<Requests.Attendance> rows){var session=require(db.one("session",sid));long oid=num(session,"offering_id");edit(a,oid,()->{for(var r:rows){access.enrolled(oid,r.studentId());if(!Set.of("PRESENT","ABSENT","LATE","EXCUSED").contains(r.status()))throw new ApiException(400,"INVALID_STATUS","Invalid attendance status");db.write("attendance",sid,r.studentId(),r.status());}return null;});}
    public void scores(Actor a,long mid,List<Requests.Score> rows){var m=require(db.one("assessment",mid));long oid=num(m,"offering_id");edit(a,oid,()->{for(var r:rows){access.enrolled(oid,r.studentId());validateScore(m,r.marks(),r.status());db.write("score",mid,r.studentId(),r.marks(),timestamp(r.submittedAt()),r.status());}return null;});}
    private static void validateScore(Map<String,Object> m,double marks,String status){if(!Double.isFinite(marks)||marks<0||marks>((Number)m.get("max_marks")).doubleValue()||!Set.of("SUBMITTED","LATE","MISSING").contains(status)||("MISSING".equals(status)&&marks!=0))throw new ApiException(400,"INVALID_SCORE","Marks must be within the assessment maximum; missing work must have zero marks");}
    private static String timestamp(String s){if(s==null||s.isBlank())return null;return LocalDateTime.parse(s.replace(' ','T')).toString().replace('T',' ');}
    public Map<String,Object> importCsv(Actor a,long oid,String kind,byte[] bytes){
        if(bytes.length>2*1024*1024)throw new ApiException(413,"FILE_TOO_LARGE","CSV files must be at most 2 MB");
        if(!Set.of("attendance","scores").contains(kind))throw new ApiException(400,"INVALID_IMPORT","Choose attendance or scores");
        return edit(a,oid,()->{var rows=Csv.parse(new String(bytes,StandardCharsets.UTF_8));var header=kind.equals("attendance")?List.of("roll_no","date","status"):List.of("assessment_title","roll_no","marks","submitted_at");
            if(rows.isEmpty()||!rows.getFirst().cells().equals(header))throw new ApiException(400,"INVALID_CSV","Expected header: "+String.join(",",header));
            var errors=new ArrayList<Map<String,Object>>();var writes=new ArrayList<Runnable>();var seen=new HashSet<String>();
            for(var row:rows.subList(1,rows.size()))try{var c=row.cells();if(c.size()!=header.size())throw new IllegalArgumentException("Wrong number of columns");
                String roll=c.get(kind.equals("attendance")?0:1);var student=db.one("roll",oid,roll);if(student==null)throw new IllegalArgumentException("Roll number is not enrolled in this offering");long studentId=num(student,"user_id");
                if(kind.equals("attendance")){LocalDate.parse(c.get(1));var session=db.one("sessionDate",oid,c.get(1));if(session==null)throw new IllegalArgumentException("No class session exists on that date");if(!Set.of("PRESENT","ABSENT","LATE","EXCUSED").contains(c.get(2)))throw new IllegalArgumentException("Invalid attendance status");long sid=num(session,"id");if(!seen.add(sid+":"+studentId))throw new IllegalArgumentException("Duplicate student/session row");writes.add(()->db.write("attendance",sid,studentId,c.get(2)));}
                else {var m=db.one("assessmentTitle",oid,c.getFirst());if(m==null)throw new IllegalArgumentException("Assessment title not found");double marks=Double.parseDouble(c.get(2));String submitted=timestamp(c.get(3));String status=submitted==null?"MISSING":(LocalDateTime.parse(submitted.replace(' ','T')).toLocalDate().isAfter(LocalDate.parse(m.get("due_date").toString()))?"LATE":"SUBMITTED");validateScore(m,marks,status);long mid=num(m,"id");if(!seen.add(mid+":"+studentId))throw new IllegalArgumentException("Duplicate student/assessment row");writes.add(()->db.write("score",mid,studentId,marks,submitted,status));}
            }catch(Exception e){errors.add(Map.of("line",row.line(),"message",e instanceof ApiException?e.getMessage():Objects.requireNonNullElse(e.getMessage(),"Invalid row")));}
            if(!errors.isEmpty())throw new ApiException(400,"CSV_ERRORS","No rows were imported. Correct these rows and retry.",errors);
            writes.forEach(Runnable::run);return Map.of("imported",writes.size());});
    }
    public void finalizeOffering(Actor a,long oid){edit(a,oid,()->{AcademicRules.weights(db.list("assessments",oid));if(db.list("roster",oid).isEmpty())throw new ApiException(409,"EMPTY_OFFERING","Enroll students before finalizing");db.write("missingScores",oid);db.write("finalizeResults",oid,oid);db.write("finalize",oid);return null;});}
    public Map<String,Object> entry(Actor a,long oid){access.offering(a,oid,false);if(a.role().equals("STUDENT"))throw new ApiException(403,"FORBIDDEN","Access denied");return Map.of("sessions",db.list("sessions",oid),"assessments",db.list("assessments",oid),"attendance",db.list("attendance",oid),"scores",db.list("scores",oid),"students",db.list("roster",oid));}
    private static Map<String,Object> require(Map<String,Object> m){if(m==null)throw new ApiException(404,"NOT_FOUND","Record not found");return m;}
    private static long num(Map<String,Object> m,String k){return ((Number)m.get(k)).longValue();}
}
