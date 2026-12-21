package edu.spp.graph;
import edu.spp.repository.DbRepository;
import edu.spp.model.Actor;
import org.springframework.stereotype.Service;
import java.util.*;
@Service
public class GraphService {
    private final DbRepository db;public GraphService(DbRepository d){db=d;}
    public SubjectGraph load(){return new SubjectGraph(db.list("subjects").stream().map(s->new SubjectGraph.Node(num(s,"id"),s.get("code").toString(),s.get("name").toString(),(int)num(s,"semester_no"))).toList(),db.list("edges").stream().map(e->new long[]{num(e,"prereq_id"),num(e,"subject_id")}).toList());}
    public Map<String,Object> graph(Actor a){var grades=new HashMap<Long,Double>();if(a!=null&&a.role().equals("STUDENT"))for(var r:db.list("resultsAll"))if(num(r,"student_id")==a.id())grades.put(num(r,"subject_id"),((Number)r.get("grade_points")).doubleValue());return load().layout(grades);}
    public void sync(){var g=load();var depths=g.depths();depths.forEach((id,depth)->db.write("dwGraph",g.downstream(id).size(),depth,id));}
    private static long num(Map<String,Object> m,String k){return ((Number)m.get(k)).longValue();}
}
