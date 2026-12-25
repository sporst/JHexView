package tv.porst.jhexview;

/**
 * Rule that colors individual bytes, for example depending on their value.
 */
@FunctionalInterface
public interface IColormap {

	/**
	 * Returns the colors of a byte. This method is called for every visible byte
	 * each time the hex view is drawn, so it should be fast.
	 *
	 * @param offset The offset of the byte, including the base address.
	 * @param value The value of the byte, from 0 to 255.
	 *
	 * @return The colors or null to keep the default colors.
	 */
	ByteColors getColors(long offset, int value);
}
