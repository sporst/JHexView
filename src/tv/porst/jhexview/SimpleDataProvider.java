package tv.porst.jhexview;

import java.util.Arrays;

/**
 * Data provider that provides data to the hex view component from a
 * static array. Use this data provider if you already have all the data
 * in memory and do not have to reload memory from an external source.
 *
 * If the hex view has a base address, pass the same address to the data
 * provider. Data at any other address is shown as undefined.
 */
public final class SimpleDataProvider extends AbstractDataProvider {

	private final byte[] m_data;

	private final long m_offset;

	/**
	 * Creates a data provider for data that starts at offset 0.
	 *
	 * @param data The data to provide.
	 */
	public SimpleDataProvider(final byte[] data) {
		this(data, 0L);
	}

	/**
	 * Creates a data provider for data that starts at a given offset.
	 *
	 * @param data The data to provide.
	 * @param offset The offset of the first byte. This is the base address of the hex view.
	 *
	 * @throws IllegalArgumentException Thrown if the offset is negative.
	 */
	public SimpleDataProvider(final byte[] data, final long offset) {

		if (offset < 0) {
			throw new IllegalArgumentException("Error: Offset can't be negative");
		}

		this.m_data = data;
		this.m_offset = offset;
	}

	@Override
	public byte[] getData(final long offset, final int length) {
		return Arrays.copyOfRange(this.m_data, (int) (offset - m_offset), (int) (offset - m_offset + length));
	}

	@Override
	public long getDataLength() {
		return this.m_data.length;
	}

	/**
	 * Returns the offset of the first byte.
	 *
	 * @return The offset of the first byte.
	 */
	public long getOffset() {
		return m_offset;
	}

	@Override
	public boolean hasData(final long offset, final int length) {
		return offset >= m_offset && offset + length <= m_offset + getDataLength();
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
	 */
	@Override
	public void setData(final long offset, final byte[] data) {

		System.arraycopy(data, 0, this.m_data, (int) (offset - m_offset), data.length);

		notifyDataChanged();
	}
}