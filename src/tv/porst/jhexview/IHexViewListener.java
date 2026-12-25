package tv.porst.jhexview;

/**
 * Is notified when the caret or the selection of a hex view changes.
 */
public interface IHexViewListener {

	/**
	 * Called after the caret or the selection changed.
	 *
	 * @param offset The offset of the first selected byte or the offset of the
	 * caret if nothing is selected.
	 * @param byteCount The number of selected bytes.
	 */
	void selectionChanged(long offset, long byteCount);
}
