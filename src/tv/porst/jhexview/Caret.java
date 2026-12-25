package tv.porst.jhexview;

import java.awt.Color;
import java.awt.Graphics;

import javax.swing.Timer;

/**
 * Blinking caret of a hex view.
 */
final class Caret {

	/**
	 * Time in milliseconds after which the caret appears or disappears.
	 */
	private static final int BLINK_TIME = 500;

	/**
	 * Is called when the caret appears or disappears.
	 */
	private final Runnable m_changed;

	/**
	 * Timer that makes the caret blink.
	 */
	private final Timer m_timer = new Timer(BLINK_TIME, event -> setVisible(!isVisible()));

	private boolean m_visible = false;

	/**
	 * Creates a new caret. It does not blink before it is started.
	 *
	 * @param changed Is called when the caret appears or disappears.
	 */
	Caret(final Runnable changed) {
		m_changed = changed;
	}

	/**
	 * Draws the caret if it is visible.
	 *
	 * @param g The graphics context where the caret is drawn.
	 * @param color The color of the caret.
	 * @param x The x coordinate of the caret.
	 * @param y The y coordinate of the top of the caret.
	 * @param height The height of the caret.
	 */
	void draw(final Graphics g, final Color color, final int x, final int y, final int height) {

		if (m_visible) {

			final Color oldColor = g.getColor();

			g.setColor(color);
			g.drawLine(x, y, x, y + height - 1);

			g.setColor(oldColor);
		}
	}

	boolean isVisible() {
		return m_visible;
	}

	void setVisible(final boolean visible) {
		m_visible = visible;

		m_changed.run();
	}

	/**
	 * Shows the caret and starts the time until it disappears again.
	 */
	void show() {
		setVisible(true);

		if (m_timer.isRunning()) {
			m_timer.restart();
		}
	}

	/**
	 * Starts blinking.
	 */
	void start() {
		m_timer.start();
	}

	/**
	 * Stops blinking and hides the caret. A running caret keeps the program alive.
	 */
	void stop() {
		m_timer.stop();

		setVisible(false);
	}
}
