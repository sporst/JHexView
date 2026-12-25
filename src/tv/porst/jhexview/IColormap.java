package tv.porst.jhexview;

import java.awt.Color;

/**
 * Rule that colors individual bytes, for example depending on their value.
 */
public interface IColormap {

	/**
	 * Determines whether the byte at the given index should be
	 * colored or not.
	 *
	 * @param data The bytes that are currently visible in the hex view, not all of its data.
	 * @param index The index of the byte in question in the data array. This is not its offset in the hex view.
	 *
	 * @return True if the byte should be colored. False, otherwise.
	 */
	boolean colorize(final byte[] data, final long index);

	/**
	 * Returns the background color that should be used to color
	 * the byte at the given index.
	 *
	 * @param data The bytes that are currently visible in the hex view, not all of its data.
	 * @param index The index of the byte in question in the data array. This is not its offset in the hex view.
	 *
	 * @return The background color to be used by that byte. Null, if
	 * the default background color should be used.
	 */
	Color getBackgroundColor(final byte[] data, final long index);

	/**
	 * Returns the foreground color that should be used to color
	 * the byte at the given index.
	 *
	 * @param data The bytes that are currently visible in the hex view, not all of its data.
	 * @param index The index of the byte in question in the data array. This is not its offset in the hex view.
	 *
	 * @return The foreground color to be used by that byte. Null, if
	 * the default foreground color should be used.
	 */
	Color getForegroundColor(final byte[] data, final long index);
}
