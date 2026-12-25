package tv.porst.jhexview;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Base class for data providers whose data can change while it is shown. Call
 * {@link #notifyDataChanged()} after every change.
 */
public abstract class AbstractDataProvider implements IDataProvider {

	/**
	 * Listeners that are notified when the data changes.
	 */
	private final List<IDataChangedListener> m_listeners = new CopyOnWriteArrayList<IDataChangedListener>();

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

	/**
	 * Notifies all listeners that the data or its size changed. Call this method
	 * in the event dispatch thread if the data is shown in a hex view.
	 */
	protected final void notifyDataChanged() {
		for (final IDataChangedListener listener : m_listeners) {
			listener.dataChanged();
		}
	}

	@Override
	public void removeListener(final IDataChangedListener listener) {
		m_listeners.remove(listener);
	}
}
