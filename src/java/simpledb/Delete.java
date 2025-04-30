package simpledb;

import java.io.IOException;

/**
 * The delete operator. Delete reads tuples from its child operator and removes
 * them from the table they belong to.
 */
public class Delete extends Operator {

    private TransactionId t;

    private OpIterator child;

    private boolean deleted;

    private static final long serialVersionUID = 1L;

    /**
     * Constructor specifying the transaction that this delete belongs to as
     * well as the child to read from.
     * 
     * @param t
     *            The transaction this delete runs in
     * @param child
     *            The child operator from which to read tuples for deletion
     */
    public Delete(TransactionId t, OpIterator child) {
        this.t = t;
        this.child = child;
        this.deleted = false;
    }

    public TupleDesc getTupleDesc() {
        Type[] types = new Type[]{Type.INT_TYPE};

        return new TupleDesc(types);
    }

    public void open() throws DbException, TransactionAbortedException {
        super.open();
        child.open();
    }

    public void close() {
        super.close();
        child.close();
    }

    public void rewind() throws DbException, TransactionAbortedException {
        child.rewind();
    }

    /**
     * Deletes tuples as they are read from the child operator. Deletes are
     * processed via the buffer pool (which can be accessed via the
     * Database.getBufferPool() method.
     * 
     * @return A 1-field tuple containing the number of deleted records.
     * @see Database#getBufferPool
     * @see BufferPool#deleteTuple
     */
    protected Tuple fetchNext() throws TransactionAbortedException, DbException {
        // return null if the tuple has been deleted
        // to prevent multiple deletions
        if (deleted) {
            return null;
        }

        BufferPool bp = Database.getBufferPool();
        int count = 0;

        // delete the tuples
        while (child.hasNext()) {
            Tuple tup = child.next();

            try {
                bp.deleteTuple(t, tup);
            } catch (IOException e) {
                throw new DbException("Deletion failed!");
            }

            count++;
        }

        // create a 1-field tuple containing the number of inserted records
        Tuple num = new Tuple(this.getTupleDesc());
        num.setField(0, new IntField(count));

        // successfully deleted
        deleted = true;

        return num;
    }

    @Override
    public OpIterator[] getChildren() {
        return new OpIterator[]{child};
    }

    @Override
    public void setChildren(OpIterator[] children) {
        if (children.length > 0) {
            child = children[0];
        }
    }

}
