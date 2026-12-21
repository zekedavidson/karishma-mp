package edu.spp;
import edu.spp.graph.SubjectGraph;
import edu.spp.service.ApiException;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
class SubjectGraphTest {
    SubjectGraph graph(){return new SubjectGraph(List.of(new SubjectGraph.Node(1,"A","A",1),new SubjectGraph.Node(2,"B","B",1),new SubjectGraph.Node(3,"C","C",2),new SubjectGraph.Node(4,"D","D",2),new SubjectGraph.Node(5,"E","E",3),new SubjectGraph.Node(6,"F","F",3)),List.of(new long[]{1,3},new long[]{2,3},new long[]{1,4},new long[]{3,5},new long[]{4,5},new long[]{3,6}));}
    @Test void ancestorsAndDescendants(){var g=graph();assertEquals(Map.of(3L,1,4L,1,1L,2,2L,2),g.ancestors(5));assertEquals(4,g.downstream(1).size());assertEquals(3,g.longestChain().size());assertEquals(2,g.depths().get(5L));}
    @Test void cycleIncludesActualPath(){var e=assertThrows(ApiException.class,()->graph().validateEdge(5,1));assertEquals("CYCLE",e.code);assertEquals(List.of(5L,1L,3L,5L),e.details);}
    @Test void semesterOrderRejected(){assertEquals("SEMESTER_ORDER",assertThrows(ApiException.class,()->graph().validateEdge(3,4)).code);}
    @Test void weightedGradesAndRootCause(){var g=graph();var grades=Map.of(1L,4d,2L,8d,3L,6d,4L,10d);var f=g.features(5,grades);assertEquals(8,f.get("prereq_direct_avg_gp"));assertEquals(22d/3,f.get("prereq_weighted_gp"),.00001);assertEquals(4,f.get("prereq_min_gp"));assertEquals(1,g.rootCause(5,grades).id());assertEquals(3,g.rootCause(5,Map.of(1L,4d,3L,4d)).id());}
    @Test void missingGradesAreMissingRatherThanZero(){var f=graph().features(5,Map.of(3L,8d));assertEquals(1,f.get("prereq_missing"));assertEquals(8,f.get("prereq_min_gp"));assertNull(graph().features(1,Map.of()).get("prereq_min_gp"));}
}
