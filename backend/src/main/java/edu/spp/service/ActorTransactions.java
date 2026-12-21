package edu.spp.service;
import edu.spp.model.Actor;
import edu.spp.repository.DbRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;
import java.util.function.Supplier;

@Component
public class ActorTransactions {
    private final TransactionTemplate tx; private final DbRepository db;
    public ActorTransactions(TransactionTemplate tx,DbRepository db) { this.tx=tx;this.db=db; }
    public <T> T run(Actor actor,Supplier<T> work) {
        return tx.execute(status->{ db.write("actor",actor==null?null:actor.id());
            try { return work.get(); } finally { db.write("actor",(Object)null); }
        });
    }
}
