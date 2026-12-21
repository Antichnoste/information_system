package org.example.lab.cache;

import jakarta.annotation.Priority;
import jakarta.interceptor.AroundInvoke;
import jakarta.interceptor.Interceptor;
import jakarta.interceptor.InvocationContext;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.PersistenceUnit;
import java.util.logging.Logger;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;

@LogCacheStats
@Interceptor
@Priority(Interceptor.Priority.APPLICATION)
public class CacheStatsInterceptor {
    private static final Logger LOG = Logger.getLogger(CacheStatsInterceptor.class.getName());

    @PersistenceUnit(unitName = "humanity")
    EntityManagerFactory factory;

    @AroundInvoke
    public Object log(InvocationContext context) throws Exception {
        Statistics stats = factory.unwrap(SessionFactory.class).getStatistics();
        if (!stats.isStatisticsEnabled()) {
            return context.proceed();
        }

        long hits = stats.getSecondLevelCacheHitCount();
        long misses = stats.getSecondLevelCacheMissCount();
        try {
            return context.proceed();
        } finally {
            LOG.info("L2 Car id=" + context.getParameters()[0]
                    + " hits=" + (stats.getSecondLevelCacheHitCount() - hits)
                    + " misses=" + (stats.getSecondLevelCacheMissCount() - misses));
        }
    }
}
