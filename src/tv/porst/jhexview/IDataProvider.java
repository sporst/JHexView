package tv.porst.jhexview;

/**
 * Provides the data that is shown in a hex view.
 *
 * Only {@link #getDataLength()} and {@link #getData(long, int)} must be
 * implemented to show fixed data that can't be edited. Extend
 * {@link AbstractDataProvider} if the data can change while it is shown.
 *
 * The offset of the first byte is always 0. The base address of the hex view
 * is not part of the offsets.
 */
public interface IDataProvider {

	/**
	 * Adds a listener that must be notified when the data changes. By default,
	 * the listener is ignored because the data never changes.
	 *
	 * @param listener The listener to add.
	 */
	default void addListener(final IDataChangedListener listener) {
	}

	/**
	 * Deletes a part of the data. The data after it moves forward.
	 *
	 * @param offset The offset of the first byte to delete.
	 * @param count The number of bytes to delete.
	 *
	 * @throws UnsupportedOperationException Thrown by default because the size of the data can't be changed.
	 */
	default void deleteData(final long offset, final long count) {
		throw new UnsupportedOperationException("Error: The size of the data can't be changed");
	}

	/**
	 * Returns a part of the data.
	 *
	 * @param offset The offset of the first byte.
	 * @param length The number of bytes.
	 *
	 * @return An array with exactly the requested bytes.
	 */
	byte[] getData(long offset, int length);

	/**
	 * Returns the size of the data.
	 *
	 * @return The number of bytes.
	 */
	long getDataLength();

	/**
	 * Determines whether a part of the data is available. If it is not, the hex
	 * view shows question marks. By default, all data is available.
	 *
	 * @param start The offset of the first byte.
	 * @param length The number of bytes.
	 *
	 * @return True, if {@link #getData(long, int)} can return the bytes. False, otherwise.
	 */
	default boolean hasData(final long start, final int length) {
		return true;
	}

	/**
	 * Inserts bytes. The data at the offset and after it moves back.
	 *
	 * @param offset The offset of the first new byte. It is the size of the data
	 * to add bytes at the end.
	 * @param data The new bytes.
	 *
	 * @throws UnsupportedOperationException Thrown by default because the size of the data can't be changed.
	 */
	default void insertData(final long offset, final byte[] data) {
		throw new UnsupportedOperationException("Error: The size of the data can't be changed");
	}

	/**
	 * Determines whether the user can edit the data. By default, this is not possible.
	 *
	 * @return True, if {@link #setData(long, byte[])} can be used. False, otherwise.
	 */
	default boolean isEditable() {
		return false;
	}

	/**
	 * Determines whether the user can insert and delete bytes if the data can be
	 * edited and the insert mode of the hex view is on. By default, this is not
	 * possible.
	 *
	 * @return True, if {@link #insertData(long, byte[])} and
	 * {@link #deleteData(long, long)} can be used. False, otherwise.
	 */
	default boolean isResizable() {
		return false;
	}

	/**
	 * Determines whether the hex view should keep asking for data that is not
	 * available yet. By default, it gives up.
	 *
	 * @return True, to ask again. False, otherwise.
	 */
	default boolean keepTrying() {
		return false;
	}

	/**
	 * Removes a listener.
	 *
	 * @param listener The listener to remove.
	 */
	default void removeListener(final IDataChangedListener listener) {
	}

	/**
	 * Overwrites a part of the data.
	 *
	 * @param offset The offset of the first byte to overwrite.
	 * @param data The new bytes.
	 *
	 * @throws UnsupportedOperationException Thrown by default because the data can't be edited.
	 */
	default void setData(final long offset, final byte[] data) {
		throw new UnsupportedOperationException("Error: The data can't be edited");
	}
}
