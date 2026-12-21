package edu.spp.features;

import edu.spp.graph.*;
import edu.spp.repository.DbRepository;
import org.springframework.stereotype.Service;
import java.time.LocalDate;
import java.util.*;

@Service
public class FeatureService {
    public static final List<String> NAMES=List.of("attendance_pct","attendance_trend","quiz_avg_pct","quiz_slope","quiz_std","assignment_avg_pct","on_time_rate","avg_days_late","missing_count","midterm_pct","has_prereqs","prereq_direct_avg_gp","prereq_min_gp","prereq_weighted_gp","prereq_missing","prior_cgpa","subject_difficulty");
    public static final List<Integer> CHECKPOINTS=List.of(0,4,6,8,10,12);
    public record Key(long student,long offering) {}
    public record Context(Map<Key,List<Map<String,Object>>> weekly,Map<Key,List<Map<String,Object>>> scores,List<Map<String,Object>> results,List<Map<String,Object>> offerings,List<Map<String,Object>> enrollments,SubjectGraph graph,Map<String,Map<String,Double>> historyCache) {
        public Context(Map<Key,List<Map<String,Object>>> weekly,Map<Key,List<Map<String,Object>>> scores,List<Map<String,Object>> results,List<Map<String,Object>> offerings,List<Map<String,Object>> enrollments,SubjectGraph graph){this(weekly,scores,results,offerings,enrollments,graph,new HashMap<>());}
    }
    private final DbRepository db;private final GraphService graphs;
    public FeatureService(DbRepository d,GraphService g){db=d;graphs=g;}
    public Context context(){return new Context(group(db.list("weeklyAll")),group(db.list("scoresAll")),db.list("resultsAll"),db.list("dwOfferings"),db.list("dwEnrollments"),graphs.load());}
    private static Map<Key,List<Map<String,Object>>> group(List<Map<String,Object>> rows){var result=new HashMap<Key,List<Map<String,Object>>>();for(var row:rows)result.computeIfAbsent(new Key(num(row,"student_key"),num(row,"offering_key")),k->new ArrayList<>()).add(row);return result;}
    public Map<String,Double> build(Context c,long studentKey,long studentId,Map<String,Object> offering,int through){
        Key key=new Key(studentKey,num(offering,"offering_key"));var f=new LinkedHashMap<String,Double>();NAMES.forEach(n->f.put(n,null));
        var weeks=c.weekly.getOrDefault(key,List.of()).stream().filter(w->num(w,"week_no")<=through).toList();
        var scores=visibleScores(c.scores.getOrDefault(key,List.of()),through);
        if(through>0){double held=sum(weeks,"sessions_held"),attended=sum(weeks,"sessions_attended");f.put("attendance_pct",held==0?null:100*attended/held);
            var recent=weeks.stream().filter(w->num(w,"week_no")>through-3).toList();double recentHeld=sum(recent,"sessions_held");f.put("attendance_trend",held==0||recentHeld==0?null:100*sum(recent,"sessions_attended")/recentHeld-100*attended/held);
            var quizzes=type(scores,"QUIZ");var assignments=type(scores,"ASSIGNMENT");var midterm=type(scores,"MIDTERM");
            f.put("quiz_avg_pct",average(quizzes,"score_pct"));f.put("quiz_slope",slope(quizzes));f.put("quiz_std",std(quizzes));
            f.put("assignment_avg_pct",average(assignments,"score_pct"));f.put("on_time_rate",assignments.isEmpty()?null:100d*assignments.stream().filter(a->a.get("status").equals("SUBMITTED")).count()/assignments.size());
            f.put("avg_days_late",average(assignments,"days_late"));f.put("missing_count",(double)assignments.stream().filter(a->a.get("status").equals("MISSING")).count());f.put("midterm_pct",through<8?null:average(midterm,"score_pct"));
        }
        LocalDate start=date(offering.get("start_date"));long subject=num(offering,"subject_id");String historyKey=studentId+":"+subject+":"+start;
        if(c.historyCache.containsKey(historyKey)){f.putAll(c.historyCache.get(historyKey));if(through==0)f.put("subject_difficulty",null);return f;}
        var history=new LinkedHashMap<String,Double>();var grades=new HashMap<Long,Double>();double points=0,credits=0,difficulty=0,subjectCount=0;
        // Strict earlier-term predicate is shared by every history-derived feature.
        for(var r:c.results)if(date(r.get("start_date")).isBefore(start)){
            if(num(r,"student_id")==studentId){double cr=num(r,"credits"),gp=num(r,"grade_points");points+=gp*cr;credits+=cr;grades.put(num(r,"subject_id"),gp);}
            if(num(r,"subject_id")==subject){difficulty+=number(r,"final_score");subjectCount++;}
        }
        history.putAll(c.graph.features(subject,grades));history.put("prior_cgpa",credits==0?null:points/credits);history.put("subject_difficulty",subjectCount==0?null:difficulty/subjectCount);c.historyCache.put(historyKey,history);f.putAll(history);if(through==0)f.put("subject_difficulty",null);return f;
    }
    public int backfill(Context c,int currentWeek){int count=0;var offerings=new HashMap<Long,Map<String,Object>>();c.offerings.forEach(o->offerings.put(num(o,"offering_key"),o));for(var e:c.enrollments){var o=offerings.get(num(e,"offering_key"));boolean completed=o.get("term_status").equals("COMPLETED");if(!completed&&!o.get("term_status").equals("IN_PROGRESS"))continue;for(int cp:CHECKPOINTS)if(completed||cp<=currentWeek){var f=build(c,num(e,"student_key"),num(e,"student_id"),o,cp);db.snapshot(num(e,"student_key"),num(e,"offering_key"),cp,cp,f);count++;}}return count;}
    public static Double slope(List<Map<String,Object>> quizzes){int n=quizzes.size();if(n<2)return n==1?0d:null;double sx=0,sy=0,sxy=0,sxx=0;for(int i=0;i<n;i++){double x=i+1,y=number(quizzes.get(i),"score_pct");sx+=x;sy+=y;sxy+=x*y;sxx+=x*x;}return (n*sxy-sx*sy)/(n*sxx-sx*sx);}
    public static List<Map<String,Object>> visibleScores(List<Map<String,Object>> scores,int through){return scores.stream().filter(s->num(s,"week_no")<=through).map(s->{if(s.get("available_week") instanceof Number available&&available.intValue()>through){var unavailable=new HashMap<>(s);unavailable.put("score_pct",0);unavailable.put("days_late",0);unavailable.put("status","MISSING");return (Map<String,Object>)unavailable;}return s;}).toList();}
    private static Double std(List<Map<String,Object>> rows){Double mean=average(rows,"score_pct");return mean==null?null:Math.sqrt(rows.stream().mapToDouble(r->Math.pow(number(r,"score_pct")-mean,2)).average().orElse(0));}
    private static List<Map<String,Object>> type(List<Map<String,Object>> rows,String type){return rows.stream().filter(r->r.get("type").equals(type)).toList();}
    public static Double average(List<Map<String,Object>> rows,String key){return rows.isEmpty()?null:sum(rows,key)/rows.size();}
    public static double sum(List<Map<String,Object>> rows,String key){return rows.stream().mapToDouble(r->number(r,key)).sum();}
    public static double number(Map<String,Object> m,String k){return ((Number)m.get(k)).doubleValue();}
    public static long num(Map<String,Object> m,String k){return ((Number)m.get(k)).longValue();}
    public static LocalDate date(Object o){return LocalDate.parse(o.toString().substring(0,10));}
}
