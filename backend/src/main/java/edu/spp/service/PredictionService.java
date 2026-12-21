package edu.spp.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import edu.spp.client.MlClient;
import edu.spp.features.FeatureService;
import edu.spp.model.*;
import edu.spp.repository.DbRepository;
import edu.spp.security.AccessPolicy;
import org.springframework.stereotype.Service;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.*;
import static edu.spp.features.FeatureService.*;

@Service
public class PredictionService {
    private final DbRepository db;private final FeatureService features;private final MlClient ml;private final ObjectMapper json;private final ActorTransactions tx;private final AccessPolicy access;
    public PredictionService(DbRepository d,FeatureService f,MlClient m,ObjectMapper j,ActorTransactions t,AccessPolicy a){db=d;features=f;ml=m;json=j;tx=t;access=a;}
    public int currentWeek(){var cfg=db.one("settings");if(cfg.get("current_week_override")!=null)return ((Number)cfg.get("current_week_override")).intValue();return db.list("terms").stream().filter(t->t.get("status").equals("IN_PROGRESS")).mapToInt(t->Math.max(0,Math.min(16,(int)(ChronoUnit.DAYS.between(date(t.get("start_date")),LocalDate.now())/7)+1))).max().orElse(0);}
    public Object models(){return ml.call("/models",null);}
    public synchronized Object train(Actor actor){var rows=new ArrayList<Map<String,Object>>();for(var r:db.list("training")){var f=new LinkedHashMap<String,Object>();NAMES.forEach(n->f.put(n,r.get(n)));rows.add(Map.of("checkpoint_week",r.get("checkpoint_week"),"term_id",r.get("term_id"),"term_start",r.get("term_start").toString(),"section",r.get("section"),"features",f,"final_score",r.get("final_score")));}if(rows.isEmpty())throw new ApiException(409,"NO_SNAPSHOTS","Run ETL before training models");var result=ml.call("/train",Map.of("rows",rows,"at_risk_below",db.one("settings").get("at_risk_below")));refresh(actor,features.context());return result;}
    @SuppressWarnings("unchecked")
    public Map<String,Object> refresh(Actor actor,Context c){
        var available=(List<Map<String,Object>>)models();if(available.isEmpty())return Map.of("predictions",0,"message","Train models to generate predictions");
        int current=currentWeek(),written=0;var cfg=db.one("settings");var byOffering=new HashMap<Long,List<Map<String,Object>>>();for(var e:c.enrollments())byOffering.computeIfAbsent(num(e,"offering_key"),k->new ArrayList<>()).add(e);
        for(var o:c.offerings())if(o.get("term_status").equals("IN_PROGRESS")){
            long ok=num(o,"offering_key"),oid=num(o,"offering_id");var enrolled=byOffering.getOrDefault(ok,List.of());
            for(int cp:CHECKPOINTS)if(cp<=current){int through=cp==CHECKPOINTS.stream().filter(k->k<=current).mapToInt(Integer::intValue).max().orElse(0)?current:cp;
                var items=new ArrayList<Map<String,Object>>();var featureByKey=new HashMap<String,Map<String,Double>>();var enrollmentByKey=new HashMap<String,Map<String,Object>>();
                for(var e:enrolled){String key=num(e,"student_key")+":"+ok;var f=features.build(c,num(e,"student_key"),num(e,"student_id"),o,through);items.add(Map.of("key",key,"features",f));featureByKey.put(key,f);enrollmentByKey.put(key,e);}
                var predictions=(List<Map<String,Object>>)ml.call("/predict",Map.of("checkpoint_week",cp,"items",items));var history=db.list("predictionHistory",oid);
                final int checkpoint=cp,week=through;
                tx.run(actor,()->{for(var p:predictions){var e=enrollmentByKey.get(p.get("key").toString());long sk=num(e,"student_key"),sid=num(e,"student_id");try{db.prediction(sk,ok,checkpoint,p.get("model_version").toString(),p,json.writeValueAsString(p.get("top_factors")));}catch(java.io.IOException ex){throw new IllegalStateException(ex);}var f=featureByKey.get(p.get("key").toString());String previous=history.stream().filter(h->num(h,"student_id")==sid&&num(h,"checkpoint_week")<checkpoint).max(Comparator.<Map<String,Object>>comparingLong(h->num(h,"checkpoint_week")).thenComparing(h->h.get("created_at").toString())).map(h->h.get("risk_level").toString()).orElse("LOW");alerts(c,o,e,checkpoint,week,p,f,previous,cfg);}db.write("riskSummary");return null;});written+=predictions.size();
            }
        }
        return Map.of("predictions",written,"currentWeek",current);
    }
    private void alerts(Context c,Map<String,Object> o,Map<String,Object> e,int cp,int through,Map<String,Object> p,Map<String,Double> f,String previous,Map<String,Object> cfg){
        long sid=num(e,"student_id"),oid=num(o,"offering_id"),subject=num(o,"subject_id");boolean downstream=c.graph().downstream(subject).size()>=3;String level=p.get("risk_level").toString();
        if(level.equals("HIGH")&&!previous.equals("HIGH"))alert(sid,oid,"RISK_HIGH","HIGH",cp,"Several signals suggest some extra support could help.",downstream);
        if(rank(level)>rank(previous))alert(sid,oid,"RISK_UP","MEDIUM",cp,"Support needs have increased since the previous checkpoint.",downstream);
        double required=number(cfg,"attendance_required");if(f.get("attendance_pct")!=null&&f.get("attendance_pct")<required){var r=recovery(c,num(e,"student_key"),num(o,"offering_key"),through,required);alert(sid,oid,"ATTENDANCE_SHORTAGE","MEDIUM",cp,r.get("sessionsNeeded")+" consecutive sessions needed to reach "+required+"%. "+r.get("reachability"),downstream);}
        if(f.get("missing_count")!=null&&f.get("missing_count")>=2)alert(sid,oid,"MISSING_WORK","MEDIUM",cp,"At least two assignments need attention. Discuss a catch-up plan.",downstream);
        if(cp==0&&((f.get("prereq_min_gp")!=null&&f.get("prereq_min_gp")<=5)||Objects.equals(f.get("prereq_missing"),1d)))alert(sid,oid,"PREREQ_GAP","LOW",cp,"Review prerequisite foundations; missing history is not evidence of low ability.",downstream);
    }
    private void alert(long sid,long oid,String type,String severity,int cp,String note,boolean raise){if(raise)severity=severity.equals("LOW")?"MEDIUM":"HIGH";db.write("alert",sid,oid,type,severity,cp,note,sid+":"+oid+":"+type+":"+cp);}
    public static int rank(String level){return switch(level){case "HIGH"->2;case "MEDIUM"->1;default->0;};}
    public Map<String,Object> recovery(Context c,long sk,long ok,int through,double required){var rows=c.weekly().getOrDefault(new Key(sk,ok),List.of()).stream().filter(w->num(w,"week_no")<=through).toList();int held=(int)sum(rows,"sessions_held"),attended=(int)sum(rows,"sessions_attended");return AcademicRules.recovery(held,attended,Math.max(0,(16-through)*3),required);}
    @SuppressWarnings("unchecked")
    public Object whatIf(Actor actor,long oid,Requests.WhatIf request){access.offering(actor,oid,false);var c=features.context();var o=c.offerings().stream().filter(v->num(v,"offering_id")==oid).findFirst().orElseThrow(()->new ApiException(409,"ETL_REQUIRED","Run ETL to prepare this offering"));var e=c.enrollments().stream().filter(v->num(v,"offering_key")==num(o,"offering_key")&&num(v,"student_id")==actor.id()).findFirst().orElseThrow(()->new ApiException(403,"FORBIDDEN","Access denied"));int week=currentWeek(),cp=CHECKPOINTS.stream().filter(k->k<=week).mapToInt(Integer::intValue).max().orElse(0);long sk=num(e,"student_key"),ok=num(o,"offering_key");var original=features.build(c,sk,actor.id(),o,week);var projected=new LinkedHashMap<>(original);var attendance=recovery(c,sk,ok,week,number(db.one("settings"),"attendance_required"));double held=num(attendance,"sessionsHeld"),attended=num(attendance,"sessionsAttended"),remaining=num(attendance,"remainingSessions");projected.put("attendance_pct",held+remaining==0?null:100*(attended+remaining*request.attendance_pct()/100)/(held+remaining));
        var scores=visibleScores(c.scores().getOrDefault(new Key(sk,ok),List.of()),week);blend(projected,scores,week,"QUIZ",6,"quiz_avg_pct",request.upcoming_quiz_pct());blend(projected,scores,week,"ASSIGNMENT",4,"assignment_avg_pct",request.upcoming_assignment_pct());
        var results=(List<Map<String,Object>>)ml.call("/predict",Map.of("checkpoint_week",cp,"items",List.of(Map.of("key","current","features",original),Map.of("key","projected","features",projected))));return Map.of("current",results.get(0),"projected",results.get(1),"change",number(results.get(1),"predicted_score")-number(results.get(0),"predicted_score"),"projectedAttendance",projected.get("attendance_pct"),"message","Illustrative estimate; changing these assumptions does not guarantee an outcome.");}
    private void blend(Map<String,Double> f,List<Map<String,Object>> all,int week,String type,int planned,String name,double upcoming){var past=all.stream().filter(s->s.get("type").equals(type)&&num(s,"week_no")<=week).toList();int remaining=Math.max(0,planned-past.size());f.put(name,(sum(past,"score_pct")+remaining*upcoming)/Math.max(1,past.size()+remaining));}
}
