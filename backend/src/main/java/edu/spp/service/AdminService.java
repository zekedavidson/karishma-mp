package edu.spp.service;
import edu.spp.model.*;
import edu.spp.repository.DbRepository;
import edu.spp.graph.GraphService;
import org.springframework.stereotype.Service;
import java.time.LocalDate;
import java.util.*;
@Service
public class AdminService {
    private final DbRepository db;private final ActorTransactions tx;private final AuthService auth;private final GraphService graphs;
    public AdminService(DbRepository d,ActorTransactions t,AuthService a,GraphService g){db=d;tx=t;auth=a;graphs=g;}
    public Object list(String entity){return db.list(entity);}
    public long createUser(Actor a,Requests.User r){return tx.run(a,()->{if(r.role()==null||r.temporaryPassword()==null)throw new ApiException(400,"VALIDATION","Role and temporary password are required");db.write("createUser",r.email().toLowerCase(Locale.ROOT),auth.hash(r.temporaryPassword()),r.role());long id=db.lastId();if(r.role().equals("STUDENT")){if(r.rollNo()==null||r.batchYear()==null||r.section()==null)throw new ApiException(400,"VALIDATION","Student roll number, batch and section are required");db.write("studentProfile",id,r.rollNo(),r.name(),r.batchYear(),r.section(),Boolean.TRUE.equals(r.lateralEntry()));}if(r.role().equals("FACULTY"))db.write("facultyProfile",id,r.name());return id;});}
    public void updateUser(Actor a,Requests.User r){tx.run(a,()->{if(r.id()==null||r.role()==null||r.active()==null)throw new ApiException(400,"VALIDATION","User id, role and active status are required");if(r.id()==a.id()&&(!r.active()||!r.role().equals("ADMIN")))throw new ApiException(409,"SELF_CHANGE","Use another administrator to change your own role or deactivate your account");var old=db.one("user",r.id());if(old==null)throw new ApiException(404,"NOT_FOUND","User not found");if(r.role().equals("STUDENT")&&db.one("student",r.id())==null)throw new ApiException(409,"PROFILE_REQUIRED","Create a student account with its academic profile");db.write("updateUser",r.email().toLowerCase(Locale.ROOT),r.role(),r.active(),r.id());if(r.role().equals("FACULTY"))db.write("facultyProfile",r.id(),r.name());if(r.role().equals("STUDENT"))db.write("updateStudentName",r.name(),r.id());return null;});}
    public long subject(Actor a,Requests.Subject r){return tx.run(a,()->{db.write("createSubject",r.code(),r.name(),r.credits(),r.semesterNo());return db.lastId();});}
    public void edge(Actor a,long id,long prereq,boolean add){tx.run(a,()->{db.lockGraph();if(add){graphs.load().validateEdge(prereq,id);db.write("addEdge",prereq,id);}else db.write("deleteEdge",prereq,id);return null;});}
    public long term(Actor a,Requests.Term r){LocalDate.parse(r.startDate());return tx.run(a,()->{db.write("createTerm",r.name(),r.startDate(),r.status());return db.lastId();});}
    public long offering(Actor a,Requests.Offering r){return tx.run(a,()->{db.write("createOffering",r.subjectId(),r.termId(),r.section(),r.facultyId());return db.lastId();});}
    public void enroll(Actor a,long oid,Requests.Enrollment r){tx.run(a,()->{db.lockOffering(oid);var o=db.one("offering",oid);if(o==null||o.get("status").equals("FINALIZED"))throw new ApiException(409,"FINALIZED","Offering is unavailable or finalized");for(long sid:r.studentIds())db.write("enroll",sid,oid);return null;});}
    public Object settings(){return db.one("settings");}
    public void settings(Actor a,Requests.Settings r){tx.run(a,()->{db.write("settings",r.atRiskBelow(),r.attendanceRequired(),r.currentWeekOverride());db.write("riskLabels",r.atRiskBelow());return null;});}
    public Object audit(String from,String to,long actor){return db.list("audit",from+" 00:00:00",to+" 23:59:59.999999",actor,actor);}
}
