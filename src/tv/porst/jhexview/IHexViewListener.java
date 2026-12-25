package tv.porst.jhexview;

/**
 * Is notified when the caret or the selection of a hex view changes.
 */
public interface IHexViewListener {

	/**
	 * Called after the caret or the selection changed. Both values are counted in
	 * hex digits. One byte has two digits.
	 *
	 * @param start The position where the selection starts, relative to the start of the data.
	 * @param length The length of the selection. It is negative if the selection
	 * ends before its start. It can be 1 if only the caret was moved.
	 */
	void selectionChanged(long start, long length);

}
