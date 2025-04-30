package simpledb;

import java.io.*;
import java.util.*;

/**
 * HeapFile is an implementation of a DbFile that stores a collection of tuples
 * in no particular order. Tuples are stored on pages, each of which is a fixed
 * size, and the file is simply a collection of those pages. HeapFile works
 * closely with HeapPage. The format of HeapPages is described in the HeapPage
 * constructor.
 * 
 * @see simpledb.HeapPage#HeapPage
 * @author Sam Madden
 */
public class HeapFile implements DbFile {

    private TupleDesc td;
    private File f;

    /**
     * Constructs a heap file backed by the specified file.
     * 
     * @param f
     *            the file that stores the on-disk backing store for this heap
     *            file.
     */
    public HeapFile(File f, TupleDesc td) {
        // some code goes here
        this.f = f;
        this.td = td;
    }

    /**
     * Returns the File backing this HeapFile on disk.
     * 
     * @return the File backing this HeapFile on disk.
     */
    public File getFile() {
        // some code goes here
        return this.f;
    }

    /**
     * Returns an ID uniquely identifying this HeapFile. Implementation note:
     * you will need to generate this tableid somewhere to ensure that each
     * HeapFile has a "unique id," and that you always return the same value for
     * a particular HeapFile. We suggest hashing the absolute file name of the
     * file underlying the heapfile, i.e. f.getAbsoluteFile().hashCode().
     * 
     * @return an ID uniquely identifying this HeapFile.
     */
    public int getId() {
        // some code goes here
        return f.getAbsoluteFile().hashCode();
    }

    /**
     * Returns the TupleDesc of the table stored in this DbFile.
     * 
     * @return TupleDesc of this DbFile.
     */
    public TupleDesc getTupleDesc() {
        // some code goes here
        return this.td;
    }

    // see DbFile.java for javadocs
    public Page readPage(PageId pid) {
        // some code goes here

        // find the byte offset
        int offset = pid.getPageNumber() * BufferPool.getPageSize();

        // use RandomAccessFile to navigate and read the file
        try (RandomAccessFile file = new RandomAccessFile(this.f, "r")) {
            // position the file pointer at the start of the page
            file.seek(offset);

            // read page.length bytes from the file into the byte array
            byte[] content = new byte[BufferPool.getPageSize()];
            file.read(content, 0, BufferPool.getPageSize());
            return new HeapPage((HeapPageId) pid, content);
        } catch (FileNotFoundException e) {
            throw new IllegalArgumentException("Page does not exist!");
        } catch (IOException e) {
            throw new IllegalArgumentException("I/O error!");
        }
    }

    // see DbFile.java for javadocs
    public void writePage(Page page) throws IOException {
        // some code goes here
        // not necessary for lab1

        int offset = page.getId().getPageNumber() * BufferPool.getPageSize();

        byte[] content = page.getPageData();

        // use RandomAccessFile to write to disk
        try (RandomAccessFile file = new RandomAccessFile(this.f, "rw")) {
            file.seek(offset);
            file.write(content);
        } catch (IOException e) {
            throw new IOException("Write failed!");
        }
    }

    /**
     * Returns the number of pages in this HeapFile.
     */
    public int numPages() {
        // some code goes here

        // round up because the remaining bytes might contain data
        return (int) Math.ceil(f.length() / BufferPool.getPageSize());
    }

    // see DbFile.java for javadocs
    public ArrayList<Page> insertTuple(TransactionId tid, Tuple t)
            throws DbException, IOException, TransactionAbortedException {
        // some code goes here
        // not necessary for lab1

        ArrayList<Page> list = new ArrayList<>();

        // iterate over the pages until we find an empty slot
        for (int i = 0; i < this.numPages(); i++) {
            HeapPageId hpId = new HeapPageId(this.getId(), i);
            HeapPage hp = (HeapPage) Database.getBufferPool().getPage(tid, hpId, Permissions.READ_WRITE);

            // checks if the page has an empty slot
            // if there is, insert tuple and return the page
            if (hp.getNumEmptySlots() > 0) {
                hp.insertTuple(t);
                list.add(hp);
                return list;
            }
        }

        // if there is no empty slots, create a new page
        HeapPageId hpId = new HeapPageId(this.getId(), this.numPages());
        HeapPage hp = new HeapPage(hpId, HeapPage.createEmptyPageData());

        // insert tuple in new page
        hp.insertTuple(t);
        list.add(hp);

        // adds the new page into the heap file
        try (FileOutputStream fos = new FileOutputStream(f, true)) {
            fos.write(hp.getPageData());
        }

        return list;
    }

    // see DbFile.java for javadocs
    public ArrayList<Page> deleteTuple(TransactionId tid, Tuple t) throws DbException,
            TransactionAbortedException {
        // some code goes here
        // not necessary for lab1

        // get the page where the tuple is stored
        RecordId rid = t.getRecordId();

        // check if rid is valid
        if (rid == null) {
            throw new DbException("RecordId is null!");
        }

        PageId pid = rid.getPageId();

        HeapPage hp = (HeapPage) Database.getBufferPool().getPage(tid, pid, Permissions.READ_WRITE);

        hp.deleteTuple(t);

        // return the arraylist of the modified page
        ArrayList<Page> list = new ArrayList<>();
        list.add(hp);

        return list;
    }

    // see DbFile.java for javadocs
    public DbFileIterator iterator(TransactionId tid) {
        // some code goes here
        return new HeapFileIterator(this, tid);
    }

    public class HeapFileIterator implements DbFileIterator {

        private HeapFile heapfile;
        private TransactionId tid;
        private int pageNum;
        private Iterator<Tuple> iterator;
        private boolean isOpen;

        public HeapFileIterator(HeapFile hf, TransactionId tid) {
            this.heapfile = hf;
            this.tid = tid;
            this.pageNum = -1;
            this.iterator = null;
            this.isOpen = false;
        }

        public void open() throws DbException, TransactionAbortedException {
            if (this.isOpen) {
                throw new DbException("Iterator is open!");
            }

            isOpen = true;
            pageNum = 0;
            getIterator(pageNum);
        }

        public void getIterator(int pageNum) throws DbException, TransactionAbortedException {
            // get Tuple iterator from HeapPage
            if (pageNum < 0 || pageNum >= heapfile.numPages()) {
                this.iterator = null;
            }
            HeapPageId pid = new HeapPageId(heapfile.getId(), pageNum);
            HeapPage page = (HeapPage) Database.getBufferPool().getPage(tid, pid, Permissions.READ_ONLY);
            this.iterator = page.iterator();
        }

        public boolean hasNext() throws DbException, TransactionAbortedException {
            if (!isOpen) {
                return false;
            }

            // checks if the current page still has tuples
            if (iterator != null && iterator.hasNext()) {
                return true;
            }

            // if the current page does not have any tuples, it will loop until it finds a page with tuples
            // or until it reaches the end of the heapfile
            while ((iterator == null || !iterator.hasNext()) && pageNum < heapfile.numPages() - 1) {
                pageNum++;
                getIterator(pageNum);
            }

            return (iterator != null && iterator.hasNext());
        }

        public Tuple next() throws DbException, TransactionAbortedException, NoSuchElementException {
            if (!isOpen) {
                throw new NoSuchElementException("Iterator is not open!");
            }

            if (!hasNext()) {
                throw new NoSuchElementException("No more tuples!");
            }

            return iterator.next();
        }

        public void rewind() throws DbException, TransactionAbortedException {
            if (!isOpen) {
                throw new DbException("Iterator is not open!");
            }

            this.close();
            this.open();
        }

        public void close() {
            this.pageNum = -1;
            this.iterator = null;
            this.isOpen = false;
        }
    }

}

