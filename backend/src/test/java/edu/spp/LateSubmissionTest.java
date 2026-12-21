package edu.spp;
import edu.spp.features.FeatureService;
import edu.spp.graph.SubjectGraph;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
class LateSubmissionTest {
    @Test void lateSubmissionDoesNotRevealItsFutureScore(){var g=new SubjectGraph(List.of(new SubjectGraph.Node(1,"A","A",1)),List.of());var score=Map.<String,Object>of("type","ASSIGNMENT","week_no",4,"available_week",5,"score_pct",95,"days_late",2,"status","LATE");var c=new FeatureService.Context(Map.of(),Map.of(new FeatureService.Key(1,1),List.of(score)),List.of(),List.of(),List.of(),g);var service=new FeatureService(null,null);Map<String,Object> offering=Map.of("offering_key",1,"subject_id",1,"start_date","2026-07-06");assertEquals(0,service.build(c,1,100,offering,4).get("assignment_avg_pct"));assertEquals(1,service.build(c,1,100,offering,4).get("missing_count"));assertEquals(95,service.build(c,1,100,offering,5).get("assignment_avg_pct"));assertEquals(0,service.build(c,1,100,offering,5).get("missing_count"));}
}
