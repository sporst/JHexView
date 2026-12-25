package tv.porst.jhexview.sample;

import java.awt.BorderLayout;
import java.awt.event.ActionEvent;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;

import javax.swing.AbstractAction;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;

import tv.porst.jhexview.JHexView;

/**
 * Sample application that demonstrates a minimal use of the JHexView component.
 * @author sp
 *
 */
public final class Main {

	public static void main(final String[] args) {
		SwingUtilities.invokeLater(Main::showWindow);
	}

	private static void showWindow() {

		final JFrame frame = new JFrame();
		frame.setLayout(new BorderLayout());
		frame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
		frame.setSize(800, 600);

		final JHexView hexView = new JHexView();
		frame.add(hexView);

		final JMenuBar menuBar = new JMenuBar();

		final JMenu menu = new JMenu("File");
		menu.add(new AbstractAction("Open") {

			@Override
			public void actionPerformed(final ActionEvent arg0) {

				final JFileChooser chooser = new JFileChooser();

				if (JFileChooser.APPROVE_OPTION == chooser.showOpenDialog(frame)) {

					final File file = chooser.getSelectedFile();

					try {
						hexView.setData(readFile(file));
					} catch (final IOException e) {
						JOptionPane.showMessageDialog(frame, "The file can't be read: " + e, "JHexView", JOptionPane.ERROR_MESSAGE);
					} catch (final OutOfMemoryError e) {
						// Use a custom data provider to show files of any size.
						JOptionPane.showMessageDialog(frame, "The file is too large for this sample.", "JHexView", JOptionPane.ERROR_MESSAGE);
					}
				}
			}
		});

		menuBar.add(menu);

		frame.setJMenuBar(menuBar);

		frame.setVisible(true);
	}

	public static byte[] readFile(final File file) throws IOException {

		if (file == null) {
			throw new IllegalArgumentException("File argument must not be null");
		}

		return Files.readAllBytes(file.toPath());
	}
}
