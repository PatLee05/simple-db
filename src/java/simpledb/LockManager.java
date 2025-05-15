package simpledb;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * This class maintains page-level locking for SimpleDB, supporting shared and exclusive locks,
 * upgrading locks, and synchronization.
 */

public class LockManager {
    private enum LockType { SHARED, EXCLUSIVE } // use an enum to represent types

    // we used wait() and notifyAll() throughout the class to manage blocking and waking threads
    // all methods are synchronized to prevent race conditions

    // representation of a lock held on a page by a transaction
    private static class Lock {
        TransactionId tid;
        LockType type;

        Lock(TransactionId tid, LockType type) {
            this.tid = tid;
            this.type = type;
        }
    }

    // DATA STRUCTURES:
    private final ConcurrentHashMap<PageId, List<Lock>> pageLocks; // PageID --> list of locks held on page
    private final ConcurrentHashMap<TransactionId, Set<PageId>> transactionLocks; // tid --> set of page ids it has locked

    public LockManager() {
        pageLocks = new ConcurrentHashMap<>();
        transactionLocks = new ConcurrentHashMap<>();
    }

    // acquire shared or exclusive lock and block if necessary using wait
    // supports lock upgrades if transaction is sole holder of a shared lick
    public synchronized void acquireLock(TransactionId tid, PageId pid, Permissions perm)
            throws TransactionAbortedException {
        LockType requestedType;
        if (perm == Permissions.READ_ONLY) {
            requestedType = LockType.SHARED;
        } else {
            requestedType = LockType.EXCLUSIVE;
        }
        long start = System.currentTimeMillis();
        while (!canGrant(tid, pid, requestedType)) {
            try {
                long elapsed = System.currentTimeMillis() - start;
                if (elapsed >= 1000) { // lock timeout time = 1000
                    throw new TransactionAbortedException();
                }
                wait(100); // wait for remaining time
            } catch (InterruptedException e) {
                throw new TransactionAbortedException();
            }
        }

        // not present --> create lock list for the page
        pageLocks.putIfAbsent(pid, new ArrayList<>());
        transactionLocks.putIfAbsent(tid, new HashSet<>());

        List<Lock> locks = pageLocks.get(pid);
        Set<PageId> lockedPages = transactionLocks.get(tid);

        // check if transaction already holds a lock
        for (Lock lock : locks) {
            if (lock.tid.equals(tid)) {
                if (lock.type == requestedType) {
                    return; // already holds the required lock
                } else if (lock.type == LockType.SHARED) {
                    // try to upgrade lock
                    if (locks.size() == 1) { //ONLY this transaction holds the lock
                        lock.type = LockType.EXCLUSIVE;
                        return;
                    }
                }
            }
        }

        // grant a new lock
        locks.add(new Lock(tid, requestedType));
        lockedPages.add(pid);
    }

    // checks if a lock can be granted
    private boolean canGrant(TransactionId tid, PageId pid, LockType requestedType) {
        List<Lock> locks = pageLocks.get(pid);
        if (locks == null || locks.isEmpty()) {
            return true; // means no locks on the page
        }

        if (requestedType == LockType.SHARED) {
            for (Lock lock : locks) {
                if (lock.type == LockType.EXCLUSIVE && !lock.tid.equals(tid)) {
                    return false;
                }
            }
            return true;
        } else {
            if (locks.size() > 1) {
                return false; // means that multiple transactions hold locks
            }
            if (locks.isEmpty()) {
                return true; // no locks
            }
            Lock lock = locks.get(0);
            return lock.tid.equals(tid); // only this transaction holds a lock
        }
    }
    
    // releases the specified lock and cleans up empty entries
    public synchronized void releaseLock(TransactionId tid, PageId pid) {
        List<Lock> locks = pageLocks.get(pid);
        if (locks != null) {
            locks.removeIf(lock -> lock.tid.equals(tid));
            if (locks.isEmpty()) {
                pageLocks.remove(pid);
            }
        }

        Set<PageId> lockedPages = transactionLocks.get(tid);
        if (lockedPages != null) {
            lockedPages.remove(pid);
            if (lockedPages.isEmpty()) {
                transactionLocks.remove(tid);
            }
        }

        notifyAll();
    }

    // releases ALL locks for a transaction, used specifically during transaction completion
    public synchronized void releaseAllLocks(TransactionId tid) {
        Set<PageId> lockedPages = transactionLocks.remove(tid);
        if (lockedPages != null) {
            for (PageId pid : lockedPages) {
                List<Lock> locks = pageLocks.get(pid);
                if (locks != null) {
                    locks.removeIf(lock -> lock.tid.equals(tid));
                    if (locks.isEmpty()) {
                        pageLocks.remove(pid);
                    }
                }
            }
        }
        notifyAll();
    }

    // check if a transaction holds a lock on a page
    public synchronized boolean holdsLock(TransactionId tid, PageId pid) {
        List<Lock> locks = pageLocks.get(pid);
        if (locks == null) {
            return false;
        }
        for (Lock lock : locks) {
            if (lock.tid.equals(tid)) {
                return true;
            }
        }
        return false;
    }

    // reset the LockManager state and clear all locks
    public synchronized void reset() {
        pageLocks.clear();
        transactionLocks.clear();
    }
}