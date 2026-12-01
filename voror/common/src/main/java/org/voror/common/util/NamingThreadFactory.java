package org.voror.common.util;

import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;

public class NamingThreadFactory implements ThreadFactory {

    private final ThreadFactory defaultFactory;
    private final String poolName;

    public NamingThreadFactory(String poolName) {
        this.defaultFactory = Executors.defaultThreadFactory();
        this.poolName = poolName;
    }

    @Override
    public Thread newThread(Runnable r) {
        Thread t = defaultFactory.newThread(r);
        if (poolName != null && !poolName.isEmpty()) {
            t.setName(poolName + "-" + t.getName());
        }
        return t;
    }
}
