package simpledb;

import java.util.ArrayList;
import java.util.HashMap;

/**
 * Knows how to compute some aggregate over a set of StringFields.
 */
public class StringAggregator implements Aggregator {

    private int gbfield;

    private Type gbfieldtype;

    private int afield;

    private Op what;

    private HashMap<Field, Integer> count;

    private static final long serialVersionUID = 1L;

    /**
     * Aggregate constructor
     * @param gbfield the 0-based index of the group-by field in the tuple, or NO_GROUPING if there is no grouping
     * @param gbfieldtype the type of the group by field (e.g., Type.INT_TYPE), or null if there is no grouping
     * @param afield the 0-based index of the aggregate field in the tuple
     * @param what aggregation operator to use -- only supports COUNT
     * @throws IllegalArgumentException if what != COUNT
     */

    public StringAggregator(int gbfield, Type gbfieldtype, int afield, Op what) {
        // some code goes here

        if (what != Op.COUNT) {
            throw new IllegalArgumentException("Operation not supported!");
        }

        this.gbfield = gbfield;
        this.gbfieldtype = gbfieldtype;
        this.afield = afield;
        this.what = what;
        this.count = new HashMap<>();
    }

    /**
     * Merge a new tuple into the aggregate, grouping as indicated in the constructor
     * @param tup the Tuple containing an aggregate field and a group-by field
     */
    public void mergeTupleIntoGroup(Tuple tup) {
        // some code goes here

        Field groupField;

        if (gbfield == Aggregator.NO_GROUPING) {
            // if NO_GROUPING, null
            groupField = null;
        } else {
            // get the value of the group-by field
            groupField = tup.getField(gbfield);
        }

        // add groupKey to HashMap if new
        if (!count.containsKey(groupField)) {
            count.put(groupField, 1);
        } else {
            // update the hashmap if not new
            count.put(groupField, count.get(groupField) + 1);
        }
    }

    /**
     * Create a OpIterator over group aggregate results.
     *
     * @return a OpIterator whose tuples are the pair (groupVal,
     *   aggregateVal) if using group, or a single (aggregateVal) if no
     *   grouping. The aggregateVal is determined by the type of
     *   aggregate specified in the constructor.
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

            aggregateVal = count.get(null);

            tup.setField(0, new IntField(aggregateVal));
            list.add(tup);
        } else { // case 2: grouping
            td = new TupleDesc(new Type[]{gbfieldtype, Type.INT_TYPE});

            // get aggregateVal per group
            for (Field group : count.keySet()) {
                Tuple tup = new Tuple(td);

                aggregateVal = count.get(group);

                tup.setField(0, group);
                tup.setField(1, new IntField(aggregateVal));
                list.add(tup);
            }
        }

        return new TupleIterator(td, list);
    }

}
