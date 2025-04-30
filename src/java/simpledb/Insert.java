package simpledb;

import java.io.IOException;

/**
 * Inserts tuples read from the child operator into the tableId specified in the
 * constructor
 */
public class Insert extends Operator {

    private static final long serialVersionUID = 1L;

    private TransactionId t;

    private OpIterator child;

    private int tableId;

    private boolean inserted;

    /**
     * Constructor.
     *
     * @param t
     *            The transaction running the insert.
     * @param child
     *            The child operator from which to read tuples to be inserted.
     * @param tableId
     *            The table in which to insert tuples.
     * @throws DbException
     *             if TupleDesc of child differs from table into which we are to
     *             insert.
     */
    public Insert(TransactionId t, OpIterator child, int tableId)
            throws DbException {
        // some code goes here

        this.t = t;
        this.child = child;
        this.tableId = tableId;
        this.inserted = false;

        TupleDesc newTD = Database.getCatalog().getTupleDesc(tableId);

        if (!newTD.equals(child.getTupleDesc())) {
            throw new DbException("The tuple descriptions don't match!");
        }
    }

    public TupleDesc getTupleDesc() {
        // some code goes here

        Type[] types = new Type[]{Type.INT_TYPE};

        return new TupleDesc(types);
    }

    public void open() throws DbException, TransactionAbortedException {
        // some code goes here

        super.open();
        child.open();
    }

    public void close() {
        // some code goes here
        super.close();
        child.close();
    }

    public void rewind() throws DbException, TransactionAbortedException {
        // some code goes here
        child.rewind();
    }

    /**
     * Inserts tuples read from child into the tableId specified by the
     * constructor. It returns a one field tuple containing the number of
     * inserted records. Inserts should be passed through BufferPool. An
     * instances of BufferPool is available via Database.getBufferPool(). Note
     * that insert DOES NOT need check to see if a particular tuple is a
     * duplicate before inserting it.
     *
     * @return A 1-field tuple containing the number of inserted records, or
     *         null if called more than once.
     * @see Database#getBufferPool
     * @see BufferPool#insertTuple
     */
    protected Tuple fetchNext() throws TransactionAbortedException, DbException {
        // some code goes here

        // return null if the tuple has been inserted
        // to prevent multiple insertions
        if (inserted) {
            return null;
        }

        BufferPool bp = Database.getBufferPool();
        int count = 0;

        // add the tuples
        while (child.hasNext()) {
            Tuple tup = child.next();

            try {
                bp.insertTuple(this.t, this.tableId, tup);
            } catch (IOException e) {
                throw new DbException("Insertion failed!");
            }

            count++;
        }

        // create a 1-field tuple containing the number of inserted records
        Tuple num = new Tuple(this.getTupleDesc());
        num.setField(0, new IntField(count));

        // successfully inserted
        inserted = true;

        return num;
    }

    @Override
    public OpIterator[] getChildren() {
        // some code goes here
        return new OpIterator[]{child};
    }

    @Override
    public void setChildren(OpIterator[] children) {
        // some code goes here
        if (children.length > 0) {
            child = children[0];
        }
    }
}
