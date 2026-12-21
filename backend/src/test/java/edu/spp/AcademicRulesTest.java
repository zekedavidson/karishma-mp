package edu.spp;
import edu.spp.service.*;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
class AcademicRulesTest {
    private final List<Map<String,Object>> scale=List.of(Map.of("grade","O","min_score",90),Map.of("grade","P","min_score",40),Map.of("grade","F","min_score",0));
    @Test void gradeBoundaries(){assertEquals("F",AcademicRules.grade(39.99,scale));assertEquals("P",AcademicRules.grade(40,scale));assertEquals("O",AcademicRules.grade(90,scale));}
    @Test void weightedFinal(){assertEquals(71,AcademicRules.finalScore(List.of(new double[]{80,100,15},new double[]{60,100,15},new double[]{100,100,20},new double[]{60,100,50})));}
    @Test void attendanceExcludesExcusedAndIncludesLate(){assertEquals(2d/3*100,AcademicRules.attendance(List.of("PRESENT","LATE","ABSENT","EXCUSED")),.0001);assertEquals(0,AcademicRules.attendance(List.of("EXCUSED")));}
    @Test void recoveryReachability(){assertEquals(8,AcademicRules.recovery(24,16,24,75).get("sessionsNeeded"));assertEquals("UNREACHABLE",AcademicRules.recovery(45,20,3,75).get("reachability"));}
    @Test void weightsMustMatchAcademicComponents(){assertThrows(ApiException.class,()->AcademicRules.weights(List.of(Map.of("type","QUIZ","weight",100))));AcademicRules.weights(List.of(Map.of("type","QUIZ","weight",15),Map.of("type","ASSIGNMENT","weight",15),Map.of("type","MIDTERM","weight",20),Map.of("type","END_SEM","weight",50)));}
    @Test void csvQuotedFieldsAndLineNumbers(){var rows=Csv.parse("roll_no,date,status\r\n\"2026,CS1\",2026-07-06,PRESENT\r\n");assertEquals(2,rows.get(1).line());assertEquals("2026,CS1",rows.get(1).cells().getFirst());assertThrows(ApiException.class,()->Csv.parse("a,b\n\"bad"));}
    @Test void exportedFormulaCellsAreEscaped(){for(String value:List.of("=1+1","+cmd","-9","@x"))assertTrue(Csv.exportCell(value).startsWith("\"'"));}
}
