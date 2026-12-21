package edu.spp.service;
import java.util.*;
public final class AcademicRules {
    private AcademicRules() {}
    public static double attendance(List<String> statuses){long held=statuses.stream().filter(s->!s.equals("EXCUSED")).count();long attended=statuses.stream().filter(s->s.equals("PRESENT")||s.equals("LATE")).count();return held==0?0:100d*attended/held;}
    public static Map<String,Object> recovery(int held,int attended,int remaining,double required){double t=required/100;int needed=Math.max(0,(int)Math.ceil((t*held-attended)/(1-t)-1e-9));return Map.of("sessionsHeld",held,"sessionsAttended",attended,"remainingSessions",remaining,"sessionsNeeded",needed,"requirement",required,"reachability",needed<=remaining?"REACHABLE":"UNREACHABLE");}
    public static String grade(double score,List<Map<String,Object>> scale){return scale.stream().filter(g->score>=((Number)g.get("min_score")).doubleValue()).max(Comparator.comparingDouble(g->((Number)g.get("min_score")).doubleValue())).orElseThrow().get("grade").toString();}
    public static double finalScore(List<double[]> scores){return Math.round(scores.stream().mapToDouble(a->a[0]/a[1]*a[2]).sum()*100d)/100d;}
    public static void weights(List<Map<String,Object>> assessments){double sum=assessments.stream().mapToDouble(m->((Number)m.get("weight")).doubleValue()).sum();if(Math.abs(sum-100)>.001)throw new ApiException(409,"INVALID_WEIGHTS","Assessment weights must sum to 100");var expected=Map.of("QUIZ",15d,"ASSIGNMENT",15d,"MIDTERM",20d,"END_SEM",50d);expected.forEach((type,weight)->{double actual=assessments.stream().filter(m->m.get("type").equals(type)).mapToDouble(m->((Number)m.get("weight")).doubleValue()).sum();if(Math.abs(actual-weight)>.001)throw new ApiException(409,"INVALID_WEIGHTS",type+" weights must total "+weight);});}
}
