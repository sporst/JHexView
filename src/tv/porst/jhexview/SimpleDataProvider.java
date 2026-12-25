package tv.porst.jhexview;

import java.util.Arrays;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Data provider that provides data to the hex view component from a
 * static array. Use this data provider if you already have all the data
 * in memory and do not have to reload memory from an external source.
 *
 * If the hex view has a base address, pass the same address to the data
 * provider. Data at any other address is shown as undefined.
 */
public final class SimpleDataProvider implements IDataProvider {

	private final byte[] m_data;

	private final long m_offset;

	/**
	 * Listeners that are notified when the data changes.
	 */
	private final List<IDataChangedListener> m_listeners = new CopyOnWriteArrayList<IDataChangedListener>();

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
	public void addListener(final IDataChangedListener listener) {

		if (listener == null) {
			throw new NullPointerException("Error: Listener can't be null");
		}

		// No duplicate listeners
		if (!m_listeners.contains(listener)) {
			m_listeners.add(listener);
		}
	}

	@Override
	public byte[] getData() {
		return getData(m_offset, getDataLength());
	}

	@Override
	public byte[] getData(final long offset, final int length) {
		return Arrays.copyOfRange(this.m_data, (int) (offset - m_offset), (int) (offset - m_offset + length));
	}

	@Override
	public int getDataLength() {
		return this.m_data.length;
	}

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

	@Override
	public boolean keepTrying() {
		return false;
	}

	@Override
	public void removeListener(final IDataChangedListener listener) {
		m_listeners.remove(listener);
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

		for (final IDataChangedListener listener : m_listeners) {
			listener.dataChanged();
		}
	}
}