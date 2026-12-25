package tv.porst.jhexview;

/**
 * Is notified when the data of a data provider changes.
 */
public interface IDataChangedListener {

	/**
	 * Called after the data or its size changed.
	 */
	void dataChanged();

}
