package edu.spp;
import edu.spp.features.FeatureService;
import edu.spp.graph.SubjectGraph;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
class FeatureLeakageTest {
    @Test void weekFiveAndCurrentTermOutcomesCannotAffectWeekFour(){var g=new SubjectGraph(List.of(new SubjectGraph.Node(1,"A","A",1)),List.of());var weekly=new ArrayList<Map<String,Object>>();weekly.add(Map.of("week_no",4,"sessions_held",3,"sessions_attended",3));var scores=new ArrayList<Map<String,Object>>();scores.add(Map.of("week_no",4,"type","QUIZ","score_pct",80));var results=new ArrayList<Map<String,Object>>();var key=new FeatureService.Key(1,1);var c=new FeatureService.Context(Map.of(key,weekly),Map.of(key,scores),results,List.of(),List.of(),g);var f=new FeatureService(null,null);Map<String,Object> offering=Map.of("offering_key",1,"subject_id",1,"start_date","2026-07-06");var before=f.build(c,1,100,offering,4);
        weekly.add(Map.of("week_no",5,"sessions_held",3,"sessions_attended",0));scores.add(Map.of("week_no",5,"type","QUIZ","score_pct",0));results.add(Map.of("start_date","2026-07-06","student_id",100,"subject_id",1,"credits",4,"grade_points",0,"final_score",0));assertEquals(before,f.build(c,1,100,offering,4));var zero=f.build(c,1,100,offering,0);assertNull(zero.get("quiz_avg_pct"));assertNull(zero.get("attendance_pct"));assertNull(zero.get("subject_difficulty"));assertNull(before.get("midterm_pct"));}
}
