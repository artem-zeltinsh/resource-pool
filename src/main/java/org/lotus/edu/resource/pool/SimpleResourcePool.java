package org.lotus.edu.resource.pool;

import org.lotus.edu.resource.Identifiable;
import org.lotus.edu.resource.ResourceNotAvailableException;

import java.util.*;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Supplier;

import static com.google.common.base.Preconditions.checkArgument;

/**
 * A thread-safe, bounded implementation of {@link ResourcePool} for reusable
 * {@link Identifiable} resources.
 *
 * The pool is initialized lazily by calling {@link #initializePool()}, which creates
 * the configured initial number of idle resources by using the supplied resource
 * factory. Resources can be acquired only after successful initialization. When an
 * idle resource is available, it is returned for use; otherwise, the pool creates a
 * new resource if doing so would not exceed the configured maximum pool size.
 *
 * Acquired resources are tracked by their {@link Identifiable#getId()} value and must
 * be returned to the pool by calling {@link #release(Identifiable)}. The identifier
 * for each managed resource is expected to be stable while the resource is managed by
 * the pool.
 *
 * Calling {@link #shutdown()} clears both idle and in-use resources and returns the
 * pool to the uninitialized state. The pool may be initialized again after shutdown.
 *
 * @param <T> the type of identifiable resource managed by this pool
 */
public class SimpleResourcePool<T extends Identifiable> implements ResourcePool<T> {
    private final int initPoolSize;
    private final int maxPoolSize;
    private final Supplier<T> resourceFactory;

    private final Deque<T> idleResources;
    private final Map<String, T> inUseResources;

    private final Lock lock = new ReentrantLock();

    enum PoolState {
        UNINITIALIZED,
        INITIALIZING,
        INITIALIZED
    }

    private PoolState state;

    public SimpleResourcePool(int initPoolSize, int maxPoolSize, Supplier<T> resourceFactory) {
        checkArgument(initPoolSize >= 0, "initPoolSize cannot be negative");
        checkArgument(maxPoolSize > 0, "maxPoolSize should be positive");
        checkArgument(maxPoolSize >= initPoolSize, "maxPoolSize cannot be less than initPoolSize");
        checkArgument(resourceFactory != null, "resourceFactory cannot be null");

        this.initPoolSize = initPoolSize;
        this.maxPoolSize = maxPoolSize;
        this.resourceFactory = resourceFactory;

        this.idleResources = new ArrayDeque<>(initPoolSize);
        this.inUseResources = new HashMap<>();
        this.state = PoolState.UNINITIALIZED;
    }

    public void initializePool() {
        this.lock.lock();
        List<T> createdResources = new ArrayList<>(initPoolSize);
        try {
            if (state == PoolState.UNINITIALIZED) {
                state = PoolState.INITIALIZING;

                for (int i = 0; i < initPoolSize; i++) {
                    createdResources.add(resourceFactory.get());
                }

                idleResources.addAll(createdResources);
                state = PoolState.INITIALIZED;
            }
        } catch (RuntimeException e) {
            state = PoolState.UNINITIALIZED;
            throw e;
        } finally {
            this.lock.unlock();
        }
    }

    public T acquire() throws ResourceNotAvailableException {
        this.lock.lock();
        try {
            if (state != PoolState.INITIALIZED) {
                throw new ResourceNotAvailableException();
            }
            if (!idleResources.isEmpty()) {
                T resource = idleResources.removeFirst();
                inUseResources.put(resource.getId(), resource);
                return resource;
            } else if (getTotalResources() < maxPoolSize) {
                T resource = resourceFactory.get();
                inUseResources.put(resource.getId(), resource);
                return resource;
            } else {
                throw new ResourceNotAvailableException();
            }
        } finally {
            this.lock.unlock();
        }
    }

    public void release(T resource) throws ResourceNotAvailableException {
        this.lock.lock();

        try {
            if (state != PoolState.INITIALIZED) {
                throw new ResourceNotAvailableException();
            }
            T removedResource = inUseResources.remove(resource.getId());
            if (removedResource != null) {
                idleResources.addLast(removedResource);
            } else {
                throw new ResourceNotAvailableException();
            }
        } finally {
            this.lock.unlock();
        }
    }

    public void shutdown() {
        this.lock.lock();
        try {
            idleResources.clear();
            inUseResources.clear();
            state = PoolState.UNINITIALIZED;
        } finally {
            this.lock.unlock();
        }
    }

    public int getAvailableResources() {
        this.lock.lock();
        try {
            return idleResources.size();
        } finally {
            this.lock.unlock();
        }
    }

    public int getResourcesInUse() {
        this.lock.lock();
        try {
            return inUseResources.size();
        } finally {
            this.lock.unlock();
        }
    }

    public int getTotalResources() {
        this.lock.lock();
        try {
            return idleResources.size() + inUseResources.size();
        } finally {
            this.lock.unlock();
        }
    }

    public int getMaxPoolSize() {
        return maxPoolSize;
    }
}
