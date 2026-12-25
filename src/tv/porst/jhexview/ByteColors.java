package tv.porst.jhexview;

import java.awt.Color;

/**
 * Colors of a single byte.
 */
public final class ByteColors {

	private final Color m_textColor;

	private final Color m_backgroundColor;

	private ByteColors(final Color textColor, final Color backgroundColor) {
		m_textColor = textColor;
		m_backgroundColor = backgroundColor;
	}

	/**
	 * Changes only the background color.
	 *
	 * @param color The background color.
	 *
	 * @return The colors.
	 */
	public static ByteColors background(final Color color) {
		return new ByteColors(null, color);
	}

	/**
	 * Changes the text color and the background color.
	 *
	 * @param textColor The text color or null to keep the default.
	 * @param backgroundColor The background color or null to keep the default.
	 *
	 * @return The colors.
	 */
	public static ByteColors of(final Color textColor, final Color backgroundColor) {
		return new ByteColors(textColor, backgroundColor);
	}

	/**
	 * Changes only the text color.
	 *
	 * @param color The text color.
	 *
	 * @return The colors.
	 */
	public static ByteColors text(final Color color) {
		return new ByteColors(color, null);
	}

	/**
	 * Returns the background color.
	 *
	 * @return The background color or null to keep the default.
	 */
	public Color getBackgroundColor() {
		return m_backgroundColor;
	}

	/**
	 * Returns the text color.
	 *
	 * @return The text color or null to keep the default.
	 */
	public Color getTextColor() {
		return m_textColor;
	}
}
