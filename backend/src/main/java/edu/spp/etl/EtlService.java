package edu.spp.etl;
import edu.spp.features.FeatureService;
import edu.spp.graph.GraphService;
import edu.spp.model.Actor;
import edu.spp.repository.DbRepository;
import edu.spp.service.PredictionService;
import edu.spp.service.ActorTransactions;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import java.util.*;
@Service
public class EtlService {
    private final DbRepository db;private final FeatureService features;private final GraphService graph;private final PredictionService predictions;private final ActorTransactions tx;
    public EtlService(DbRepository d,FeatureService f,GraphService g,PredictionService p,ActorTransactions tx){db=d;features=f;graph=g;predictions=p;this.tx=tx;}
    public synchronized Object run(Actor actor){db.etl();var context=features.context();int count=tx.run(actor,()->{graph.sync();return features.backfill(context,predictions.currentWeek());});var result=new LinkedHashMap<String,Object>();result.put("snapshots",count);result.put("run",db.list("etlRuns").getFirst());result.putAll(predictions.refresh(actor,context));return result;}
    @Scheduled(cron="0 0 2 * * *") public void nightly(){try{run(null);}catch(Exception e){System.err.println("Nightly ETL could not complete; inspect ETL runs and service availability.");}}
}
