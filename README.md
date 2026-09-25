# Resource Pool
A thread-safe resource pool implementation for managing reusable resources.

## Key design considerations
1. Use Deque to hold the available resources, so we can pop resources from the deque, when acquiring, 
and push them back to the deque, when releasing.
2. Use a HashMap to hold the resources in use, so we can check if a resource is already in use when acquiring or releasing.
3. Use a ReentrantLock to synchronize access to the pool; acquisition fails immediately when no resources are available.
