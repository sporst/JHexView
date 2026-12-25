package tv.porst.jhexview;

import java.util.Arrays;

/**
 * Data provider that provides data to the hex view component from a
 * static array. Use this data provider if you already have all the data
 * in memory and do not have to reload memory from an external source. Bytes
 * can be overwritten, but not inserted or deleted.
 */
public final class SimpleDataProvider extends AbstractDataProvider {

	private final byte[] m_data;

	/**
	 * Creates a data provider for an array.
	 *
	 * @param data The data to provide. Edits change this array.
	 *
	 * @throws NullPointerException Thrown if the data is null.
	 */
	public SimpleDataProvider(final byte[] data) {

		if (data == null) {
			throw new NullPointerException("Error: Data can't be null");
		}

		this.m_data = data;
	}

	/**
	 * Checks an area before its offset is converted to an array index.
	 */
	private void checkArea(final long offset, final int length) {
		if (!hasData(offset, length)) {
			throw new IndexOutOfBoundsException("Error: Invalid area: " + length + " bytes at offset " + offset);
		}
	}

	@Override
	public byte[] getData(final long offset, final int length) {
		checkArea(offset, length);

		return Arrays.copyOfRange(this.m_data, (int) offset, (int) offset + length);
	}

	@Override
	public long getDataLength() {
		return this.m_data.length;
	}

	@Override
	public boolean hasData(final long offset, final int length) {
		return offset >= 0 && length >= 0 && offset <= getDataLength() - length;
	}

	@Override
	public boolean isEditable() {
		return true;
	}

	/**
	 * Overwrites a part of the data and notifies the listeners. Call this method
	 * in the event dispatch thread if the data is shown in a hex view.
	 *
	 * @param offset The offset of the first byte to overwrite.
	 * @param data The new bytes.
	 *
	 * @throws IndexOutOfBoundsException Thrown if the bytes do not fit into the data.
	 */
	@Override
	public void setData(final long offset, final byte[] data) {

		checkArea(offset, data.length);

		System.arraycopy(data, 0, this.m_data, (int) offset, data.length);

		notifyDataChanged();
	}
}