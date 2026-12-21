package edu.spp.graph;

import edu.spp.service.ApiException;
import java.util.*;

/** Directed prerequisite -> subject graph, using only standard Java collections. */
public class SubjectGraph {
    public record Node(long id,String code,String name,int semester) {}
    private final Map<Long,Node> nodes=new LinkedHashMap<>();
    private final Map<Long,List<Long>> forward=new HashMap<>(),reverse=new HashMap<>();
    public SubjectGraph(List<Node> subjects,List<long[]> edges) {
        for(var n:subjects) {nodes.put(n.id,n);forward.put(n.id,new ArrayList<>());reverse.put(n.id,new ArrayList<>());}
        for(var e:edges) {require(e[0]);require(e[1]);forward.get(e[0]).add(e[1]);reverse.get(e[1]).add(e[0]);}
        topological();
    }
    private void require(long id) {if(!nodes.containsKey(id))throw new ApiException(400,"UNKNOWN_SUBJECT","Subject does not exist");}
    public Node node(long id) {require(id);return nodes.get(id);}
    public void validateEdge(long prerequisite,long subject) {
        require(prerequisite);require(subject);
        var path=path(subject,prerequisite,new HashSet<>());
        if(path!=null) {var cycle=new ArrayList<Long>();cycle.add(prerequisite);cycle.addAll(path);throw new ApiException(409,"CYCLE","This prerequisite would create a cycle",cycle);}
        if(nodes.get(prerequisite).semester>=nodes.get(subject).semester)throw new ApiException(409,"SEMESTER_ORDER","Prerequisites must belong to an earlier semester");
    }
    private List<Long> path(long from,long to,Set<Long> seen) {
        if(from==to)return new ArrayList<>(List.of(from));if(!seen.add(from))return null;
        for(long next:forward.get(from)) {var rest=path(next,to,seen);if(rest!=null){rest.addFirst(from);return rest;}}return null;
    }
    public List<Long> topological() {
        var degree=new HashMap<Long,Integer>();var q=new ArrayDeque<Long>();
        nodes.keySet().forEach(n->{degree.put(n,reverse.get(n).size());if(degree.get(n)==0)q.add(n);});
        var order=new ArrayList<Long>();while(!q.isEmpty()){long n=q.remove();order.add(n);for(long v:forward.get(n))if(degree.merge(v,-1,Integer::sum)==0)q.add(v);}
        if(order.size()!=nodes.size())throw new ApiException(409,"CYCLE","The subject graph contains a cycle");return order;
    }
    private Map<Long,Integer> bfs(long subject,Map<Long,List<Long>> adjacency) {
        require(subject);var depths=new LinkedHashMap<Long,Integer>();var q=new ArrayDeque<Long>();q.add(subject);
        while(!q.isEmpty()){long n=q.remove();int depth=n==subject?0:depths.get(n);for(long v:adjacency.get(n))if(v!=subject&&!depths.containsKey(v)){depths.put(v,depth+1);q.add(v);}}return depths;
    }
    public Map<Long,Integer> ancestors(long subject){return bfs(subject,reverse);}
    public Map<Long,Integer> downstream(long subject){return bfs(subject,forward);}
    public Map<Long,Integer> depths() {
        var depth=new LinkedHashMap<Long,Integer>();for(long id:topological()){int d=0;for(long p:reverse.get(id))d=Math.max(d,depth.get(p)+1);depth.put(id,d);}return depth;
    }
    public List<Long> longestChain() {
        var best=new HashMap<Long,List<Long>>();List<Long> longest=List.of();for(long id:topological()){List<Long> prev=List.of();for(long p:reverse.get(id))if(best.get(p).size()>prev.size())prev=best.get(p);var chain=new ArrayList<>(prev);chain.add(id);best.put(id,chain);if(chain.size()>longest.size())longest=chain;}return longest;
    }
    public Map<String,Double> features(long subject,Map<Long,Double> grades) {
        var result=new LinkedHashMap<String,Double>();var all=ancestors(subject);var direct=reverse.get(subject);
        boolean missing=all.keySet().stream().anyMatch(p->!grades.containsKey(p));
        var directGrades=direct.stream().filter(grades::containsKey).mapToDouble(grades::get).toArray();
        double weighted=0,total=0;Double min=null;
        for(var e:all.entrySet())if(grades.containsKey(e.getKey())){double gp=grades.get(e.getKey()),weight=Math.pow(.5,e.getValue()-1);weighted+=gp*weight;total+=weight;min=min==null?gp:Math.min(min,gp);}
        result.put("has_prereqs",direct.isEmpty()?0d:1d);result.put("prereq_direct_avg_gp",directGrades.length==0?null:Arrays.stream(directGrades).average().orElseThrow());
        result.put("prereq_min_gp",min);result.put("prereq_weighted_gp",total==0?null:weighted/total);result.put("prereq_missing",missing?1d:0d);return result;
    }
    public Node rootCause(long subject,Map<Long,Double> grades) {
        var ancestors=ancestors(subject);return ancestors.keySet().stream().filter(grades::containsKey).min(Comparator.<Long>comparingDouble(grades::get).thenComparingInt(ancestors::get)).map(nodes::get).orElse(null);
    }
    public Map<String,Object> layout(Map<Long,Double> grades) {
        var depths=depths();var orders=new HashMap<Integer,Integer>();var layout=new ArrayList<Map<String,Object>>();
        for(var node:nodes.values()){int layer=depths.get(node.id);var n=new LinkedHashMap<String,Object>();n.put("id",node.id);n.put("code",node.code);n.put("name",node.name);n.put("semester",node.semester);n.put("layer",layer);n.put("order",orders.merge(layer,1,Integer::sum)-1);n.put("descendantCount",downstream(node.id).size());n.put("gradePoints",grades.get(node.id));layout.add(n);}
        var edges=new ArrayList<Map<String,Long>>();forward.forEach((p,children)->children.forEach(s->edges.add(Map.of("from",p,"to",s))));
        return Map.of("nodes",layout,"edges",edges,"longestChain",longestChain());
    }
}
