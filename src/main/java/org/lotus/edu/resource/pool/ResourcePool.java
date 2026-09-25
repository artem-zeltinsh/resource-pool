package org.lotus.edu.resource.pool;

import org.lotus.edu.resource.Identifiable;
import org.lotus.edu.resource.ResourceNotAvailableException;

/**
 * Defines a pool that manages reusable identifiable resources.
 *
 * A resource pool maintains a bounded collection of resources that can be acquired,
 * used, and released for later reuse. Implementations are responsible for creating
 * the initial resources during initialization, tracking resources that are currently
 * available or in use, enforcing the configured maximum pool size, and releasing
 * managed resources during shutdown.
 *
 * Resources returned by this pool are expected to provide a stable identifier through
 * the {@link Identifiable} contract. A resource acquired from the pool must be returned
 * by calling {@code release(Object)} when it is no longer needed.
 *
 * @param <T> the type of identifiable resource managed by this pool
 */
public interface ResourcePool<T extends Identifiable> {

    /**
     * Initializes this resource pool and creates the initial set of available resources.
     *
     * If the pool has already been initialized, this method has no effect and does not
     * create additional resources. After successful initialization, resources may be
     * acquired from and released back to the pool.
     *
     * @throws RuntimeException if resource creation fails during initialization
     */
    void initializePool();

    /**
     * Acquires a resource from the pool.
     *
     * If there are available resources in the pool, one of them is returned. If all
     * resources are currently in use and the maximum pool size has not been reached,
     * a new resource is created and returned. If the maximum pool size has been reached
     * and no resources are available, a ResourceNotAvailableException is thrown.
     *
     * @return an available resource from the pool
     * @throws ResourceNotAvailableException if no resources are available and the maximum
     *                                       pool size has been reached
     */
    T acquire() throws ResourceNotAvailableException;

    /**
     * Releases a previously acquired resource back to the pool.
     *
     * The resource is made available for subsequent acquisition. If the pool is not
     * initialized, or if the specified resource is not currently in use by this pool,
     * a ResourceNotAvailableException is thrown.
     *
     * @param resource the resource to release back to the pool
     * @throws ResourceNotAvailableException if the pool is not initialized or the resource
     *                                       is not currently in use by this pool
     */
    void release(T resource) throws ResourceNotAvailableException;

    /**
     * Shuts down the resource pool and releases all resources.
     */
    void shutdown();

    /**
     * Returns the number of resources currently available for acquisition in this pool.
     *
     * @return the number of idle resources available in the pool
     */
    int getAvailableResources();

    /**
     * Returns the number of resources currently acquired from this pool and not yet released.
     *
     * @return the number of resources currently in use
     */
    int getResourcesInUse();

    /**
     * Returns the total number of resources currently managed by this pool, including both
     * resources available for acquisition and resources currently in use.
     *
     * @return the total number of resources in the pool
     */
    int getTotalResources();

    /**
     * Returns the maximum number of resources that this pool can manage.
     *
     * @return the configured maximum pool size
     */
    int getMaxPoolSize();
}
