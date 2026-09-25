package org.lotus.edu.resource.pool;

import org.junit.jupiter.api.Test;
import org.lotus.edu.resource.Resource;
import org.lotus.edu.resource.ResourceNotAvailableException;

import java.util.LinkedList;
import java.util.Queue;
import java.util.concurrent.*;
import java.util.function.Supplier;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;
import static org.lotus.edu.resource.pool.SynchronizedResourcePoolTest.PoolStats.of;

public class SynchronizedResourcePoolTest {
    private final Supplier<Resource> resourceFactory = Resource::new;

    @Test
    void whenMinPoolSizeNegative_thenThrowsException() {
        assertThrows(IllegalArgumentException.class, () -> new SimpleResourcePool<>(-1, 0, resourceFactory));
    }

    @Test
    void whenMaxPoolSizeNegative_thenThrowsException() {
        assertThrows(IllegalArgumentException.class, () -> new SimpleResourcePool<>(0, -1, resourceFactory));
    }

    @Test
    void whenMinPoolSizeGreaterThanMaxPoolSize_thenThrowsException() {
        assertThrows(IllegalArgumentException.class, () -> new SimpleResourcePool<>(2, 1, resourceFactory));
    }

    @Test
    void whenResourceFactoryIsNull_ThrowsException() {
        assertThrows(IllegalArgumentException.class, () -> new SimpleResourcePool<>(1, 2, null));
    }

    @Test
    void whenPoolIsInitialized_thenActualPoolSizeShouldBeEqualToInitPoolSize() {
        ResourcePool<Resource> pool = new SimpleResourcePool<>(1, 2, resourceFactory);
        assertEquals(0, pool.getAvailableResources());

        pool.initializePool();
        assertEquals(1, pool.getAvailableResources());
    }

    @Test
    void whenPoolIsInitialized_thenInitializingAgainShouldNotChangePoolSize() {
        ResourcePool<Resource> pool = new SimpleResourcePool<>(1, 2, resourceFactory);

        pool.initializePool();
        assertEquals(1, pool.getAvailableResources());

        pool.initializePool();
        assertEquals(1, pool.getAvailableResources());
        assertEquals(2, pool.getMaxPoolSize());
    }

    @Test
    void whenResourceIsAcquired_thenAvailableResourceCountShouldDecreaseAndInUseResourceCountShouldIncrease()
            throws ResourceNotAvailableException {
        ResourcePool<Resource> pool = new SimpleResourcePool<>(2, 3, resourceFactory);
        pool.initializePool();

        assertEquals(of(2, 0, 2), of(pool));

        assertNotNull(pool.acquire());
        assertEquals(of(1, 1, 2), of(pool));

        assertNotNull(pool.acquire());
        assertEquals(of(0, 2, 2), of(pool));

        assertNotNull(pool.acquire());
        assertEquals(of(0, 3, 3), of(pool));

        assertThrows(ResourceNotAvailableException.class, pool::acquire);
        assertEquals(of(0, 3, 3), of(pool));
    }

    @Test
    void whenResourceIsReleased_thenAvailableResourceCountShouldIncreaseAndInUseResourceCountShouldDecrease()
            throws ResourceNotAvailableException {
        ResourcePool<Resource> pool = new SimpleResourcePool<>(2, 3, resourceFactory);
        pool.initializePool();

        Queue<Resource> acquiredResources = new LinkedList<>();
        for (int i = 0; i < 3; i++) {
            acquiredResources.offer(pool.acquire());
        }
        assertEquals(of(0, 3, 3), of(pool));

        pool.release(acquiredResources.poll());
        assertEquals(of(1, 2, 3), of(pool));

        pool.release(acquiredResources.poll());
        assertEquals(of(2, 1, 3), of(pool));

        pool.release(acquiredResources.poll());
        assertEquals(of(3, 0, 3), of(pool));

        assertThrows(ResourceNotAvailableException.class, () -> pool.release(new Resource()));
    }

    @Test
    void whenPoolIsShutdown_thenResourcesShouldBeClearedAndPoolShouldBeReset()
            throws ResourceNotAvailableException {
        ResourcePool<Resource> pool = new SimpleResourcePool<>(2, 3, resourceFactory);
        pool.initializePool();

        Resource acquiredResource = pool.acquire();
        assertEquals(of(1, 1, 2), of(pool));

        pool.shutdown();

        assertEquals(of(0, 0, 0), of(pool));
        assertThrows(ResourceNotAvailableException.class, pool::acquire);
        assertThrows(ResourceNotAvailableException.class, () -> pool.release(acquiredResource));

        pool.initializePool();
        assertEquals(of(2, 0, 2), of(pool));
    }

    @Test
    void whenNumberOfThreadsExceedsPoolSize_thenTheTotalCountShouldNotExceedMaxPoolSize() throws InterruptedException {
        final int threadCount = 20;

        ResourcePool<Resource> pool = new SimpleResourcePool<>(5, 10, resourceFactory);
        pool.initializePool();

        BlockingQueue<Resource> acquiredResources = new LinkedBlockingQueue<>();
        CountDownLatch acquireCountDownLatch = new CountDownLatch(threadCount);
        Runnable acquireTask = () -> {
            try {
                Resource resource = pool.acquire();
                acquiredResources.offer(resource);
                System.out.println(Thread.currentThread().getName() + " acquired resource " + resource.getId());
            } catch (ResourceNotAvailableException e) {
                System.err.println("Error acquiring resource");
            } finally {
                acquireCountDownLatch.countDown();
            }
        };

        IntStream.range(0, threadCount).forEach(_ -> new Thread(acquireTask).start());
        acquireCountDownLatch.await();
        assertEquals(of(0, 10, 10), of(pool));

        CountDownLatch releaseCountDownLatch = new CountDownLatch(10);
        Runnable releaseTask = () -> {
            try {
                Resource resource = acquiredResources.poll();
                pool.release(resource);
                System.out.println(Thread.currentThread().getName() + " released resource " + resource.getId());
            } catch (ResourceNotAvailableException e) {
                System.err.println("Error acquiring resource");
            } finally {
                releaseCountDownLatch.countDown();
            }
        };
        IntStream.range(0, 10).forEach(_ -> new Thread(releaseTask).start());
        releaseCountDownLatch.await();
        assertEquals(of(10, 0, 10), of(pool));
    }

    record PoolStats(int available, int inUse, int total) {
        public static PoolStats of(int available, int inUse, int total) {
            return new PoolStats(available, inUse, total);
        }

        public static PoolStats of(ResourcePool<Resource> pool) {
            return new PoolStats(pool.getAvailableResources(), pool.getResourcesInUse(), pool.getTotalResources());
        }
    }
}
