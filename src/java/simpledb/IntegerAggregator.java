package simpledb;

import java.util.ArrayList;
import java.util.HashMap;

/**
 * Knows how to compute some aggregate over a set of IntFields.
 */
public class IntegerAggregator implements Aggregator {

    private int gbfield;

    private Type gbfieldtype;

    private int afield;

    private Op what;

    private HashMap<Field, Integer> aggr; // used for storing the aggregates

    private HashMap<Field, Integer> count; // used for the AVERAGE operation

    private static final long serialVersionUID = 1L;

    /**
     * Aggregate constructor
     * 
     * @param gbfield
     *            the 0-based index of the group-by field in the tuple, or
     *            NO_GROUPING if there is no grouping
     * @param gbfieldtype
     *            the type of the group by field (e.g., Type.INT_TYPE), or null
     *            if there is no grouping
     * @param afield
     *            the 0-based index of the aggregate field in the tuple
     * @param what
     *            the aggregation operator
     */

    public IntegerAggregator(int gbfield, Type gbfieldtype, int afield, Op what) {
        // some code goes here

        this.gbfield = gbfield;
        this.gbfieldtype = gbfieldtype;
        this.afield = afield;
        this.what = what;
        this.aggr = new HashMap<>();
        this.count = new HashMap<>();
    }

    /**
     * Merge a new tuple into the aggregate, grouping as indicated in the
     * constructor
     * 
     * @param tup
     *            the Tuple containing an aggregate field and a group-by field
     */
    public void mergeTupleIntoGroup(Tuple tup) {
        // some code goes here

        // find out the group-by field in the tuple
        Field groupField;

        if (gbfield == Aggregator.NO_GROUPING) {
            // if NO_GROUPING, null
            groupField = null;
        } else {
            // get the value of the group-by field
            groupField = tup.getField(gbfield);
        }

        // get the aggregate value
        IntField ifield = (IntField) tup.getField(afield);
        int val = ifield.getValue();

        // add groupKey to HashMap if new
        if (!aggr.containsKey(groupField)) {
            // no need to update aggr if Op.COUNT
            // because aggr is not used
            if (what == Op.COUNT) {
               aggr.put(groupField, 1);
            } else {
                aggr.put(groupField, val);
            }

            count.put(groupField, 1);
        } else {
            // update the aggregate value based on the operation
            if (what == Op.COUNT) {
                count.put(groupField, count.get(groupField) + 1);
            } else if (what == Op.AVG) {
                aggr.put(groupField, aggr.get(groupField) + val);
                count.put(groupField, count.get(groupField) + 1);
            } else if (what == Op.SUM) {
                aggr.put(groupField, aggr.get(groupField) + val);
            } else if (what == Op.MIN) {
                aggr.put(groupField, Math.min(aggr.get(groupField), val));
            } else if (what == Op.MAX) {
                aggr.put(groupField, Math.max(aggr.get(groupField), val));
            } else {
                throw new UnsupportedOperationException("Unsupported operation!");
            }
        }
    }

    /**
     * Create a OpIterator over group aggregate results.
     * 
     * @return a OpIterator whose tuples are the pair (groupVal, aggregateVal)
     *         if using group, or a single (aggregateVal) if no grouping. The
     *         aggregateVal is determined by the type of aggregate specified in
     *         the constructor.
     */
    public OpIterator iterator() {
        // some code goes here

        ArrayList<Tuple> list = new ArrayList<>();
        TupleDesc td;
        int aggregateVal;

        // case 1: no grouping
        if (gbfield == Aggregator.NO_GROUPING) {
            td = new TupleDesc(new Type[]{Type.INT_TYPE});
            Tuple tup = new Tuple(td);

            // get aggregateVal
            // use 'null' key

            if (what == Op.COUNT) {
                aggregateVal = count.get(null);
            } else if (what == Op.AVG) {
                aggregateVal = aggr.get(null) / count.get(null);
            } else {
                aggregateVal = aggr.get(null);
            }

            tup.setField(0, new IntField(aggregateVal));
            list.add(tup);
        } else { // case 2: grouping
            td = new TupleDesc(new Type[]{gbfieldtype, Type.INT_TYPE});

            for (Field group : aggr.keySet()) {
                Tuple tup = new Tuple(td);
                if (what == Op.COUNT) {
                    aggregateVal = count.get(group);
                } else if (what == Op.AVG) {
                    aggregateVal = aggr.get(group) / count.get(group);
                } else {
                    aggregateVal = aggr.get(group);
                }

                tup.setField(0, group);
                tup.setField(1, new IntField(aggregateVal));
                list.add(tup);
            }
        }

        return new TupleIterator(td, list);
    }

}
