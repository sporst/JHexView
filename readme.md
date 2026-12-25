# JHexView

A Swing component for displaying and editing binary data in Java applications such as hex editors and memory inspectors.

![JHexView showing a Java class file, with a colored range and a selection](docs/screenshot.png)

## Features

- Side-by-side hex and ASCII views, both editable
- Data from memory, or loaded on demand from an external source
- Configurable bytes per row and column, with optional byte flipping for little-endian data
- 32-bit and 64-bit offsets with a custom base address
- Coloring of byte ranges, or of individual bytes by your own rules
- Custom context menus and selection listeners
- Configurable colors and font, and sharp text on scaled screens

## Requirements

- Java 8 or newer to use the component
- A JDK that can run Gradle 8.14 and compile for Java 8 to build it (tested with JDK 21)

## Try it

```sh
git clone https://github.com/sporst/JHexView
cd JHexView
./gradlew runSample
```

On Windows, use `gradlew.bat` instead of `./gradlew`.

## Installation

JHexView is not published to a Maven repository. Build it from source:

```sh
./gradlew build
```

Then add `build/libs/jhexview-1.0.0.jar` to the classpath of your application. It has no dependencies.

## Usage

This program shows the file passed on the command line:

```java
import java.awt.Color;
import java.nio.file.Files;
import java.nio.file.Paths;

import javax.swing.JFrame;
import javax.swing.SwingUtilities;

import tv.porst.jhexview.JHexView;

public class Example {

	public static void main(final String[] args) throws Exception {
		final byte[] data = Files.readAllBytes(Paths.get(args[0]));

		SwingUtilities.invokeLater(() -> {
			final JHexView hexView = new JHexView();
			hexView.setData(data);

			// Highlight the first four bytes.
			hexView.colorize(0, 4, Color.BLACK, Color.ORANGE);

			final JFrame frame = new JFrame("JHexView");
			frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
			frame.add(hexView);
			frame.setSize(800, 600);
			frame.setVisible(true);
		});
	}
}
```

The view works directly on the array you pass in, so edits made in the view change that array. Pass a copy to keep the original.

To change the data from your program, use a `SimpleDataProvider`. Its `setData()` method also updates the view:

```java
final SimpleDataProvider provider = new SimpleDataProvider(data);
hexView.setData(provider);
provider.setData(0x10, new byte[] { 1, 2, 3 });
```

If the data is not valid at the moment, for example while a debugged program is running, `hexView.setDefinitionStatus(DefinitionStatus.UNDEFINED)` shows `??` instead. `hexView.setEnabled(false)` grays out the data and ignores input.

### Base address

Pass the offset of the first byte if it is not 0:

```java
hexView.setData(data, 0x400000);
```

For custom data providers, call `hexView.setBaseAddress()`. The offsets passed to a data provider always start at 0.

Offsets are shown with 8 digits, or with 16 if they do not fit. Call `hexView.setAddressMode()` to always use one of them.

### Custom data providers

Implement `IDataProvider` to show data that is not in an array. Data that never changes only needs two methods. This provider shows files of any size without loading them into memory:

```java
public final class FileDataProvider implements IDataProvider {

	private final RandomAccessFile file;

	public FileDataProvider(final RandomAccessFile file) {
		this.file = file;
	}

	@Override
	public long getDataLength() {
		try {
			return file.length();
		} catch (final IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	@Override
	public byte[] getData(final long offset, final int length) {
		try {
			final byte[] bytes = new byte[length];
			file.seek(offset);
			file.readFully(bytes);
			return bytes;
		} catch (final IOException e) {
			throw new UncheckedIOException(e);
		}
	}
}
```

- **Data that changes:** extend `AbstractDataProvider` and call `notifyDataChanged()` after every change.
- **Editing:** return `true` from `isEditable()` and implement `setData()`.
- **Inserting and deleting:** also return `true` from `isResizable()`, implement `insertData()` and `deleteData()`, and call `hexView.setInsertMode(true)`. `SimpleDataProvider` does not support this because the size of an array is fixed.
- **Loading on demand:** return `false` from `hasData()` while data is missing. The view asks again every second for as long as `keepTrying()` returns `true`.

### Coloring

`colorize()` colors a fixed range, and `uncolorize()` removes the colors:

```java
hexView.colorize(offset, size, Color.BLACK, Color.ORANGE);
hexView.uncolorize(offset, size);
```

If ranges overlap, the newest colors are shown. To color and uncolor independent layers, pass a level from 0 to 9 as the first argument. The lowest level is shown on top.

To color bytes by their value or offset, set a rule. It returns `null` for bytes that keep the default colors:

```java
// Gray out zero bytes and highlight everything that is not ASCII.
hexView.setColormap((offset, value) ->
	value == 0 ? ByteColors.text(Color.LIGHT_GRAY)
	: value > 127 ? ByteColors.background(Color.PINK)
	: null);
```

### Fonts and dark themes

`setFont()` and `setFontSize()` change the font. Fonts whose characters all have the same width look best.

All colors can be changed, too. This is a dark theme:

```java
final Color background = new Color(0x1E1E1E);
final Color text = new Color(0xD4D4D4);

hexView.setBackgroundColorOffsetView(new Color(0x2D2D2D));
hexView.setBackgroundColorHexView(background);
hexView.setBackgroundColorAsciiView(background);
hexView.setFontColorOffsetView(new Color(0x858585));
hexView.setFontColorHexView1(text);
hexView.setFontColorHexView2(new Color(0x9CDCFE));
hexView.setFontColorAsciiView(text);
hexView.setFontColorDisabled(new Color(0x6A6A6A));
hexView.setSelectionColor(new Color(0x264F78));
hexView.setHighlightColor(new Color(0x3A3D41));
hexView.setSeparatorColor(new Color(0x555555));
hexView.setCaretColor(Color.WHITE);
```

Selected bytes keep the text colors of ranges and rules that have no background color of their own. Call `setFontColorSelection()` to use one text color for all selected bytes.

### Context menus and selection

```java
hexView.setMenuCreator(offset -> {
	final JPopupMenu menu = new JPopupMenu();
	menu.add(String.format("Offset %X", offset));
	return menu;
});

hexView.addHexListener((offset, byteCount) ->
	System.out.printf("Selected %d bytes at %X%n", byteCount, offset));
```

Offsets include the base address, and selections are counted in bytes:

```java
hexView.setSelection(0x400010, 4);
final byte[] selected = hexView.getSelectedBytes();
hexView.clearSelection();
```

`setSelection()` puts the caret behind the selected bytes. To choose where the caret is, pass both ends of the selection:

```java
hexView.setSelectionEnds(0x400014, 0x400010); // The caret is before the four bytes.
hexView.setSelectionEnds(hexView.getSelectionAnchor(), 0x400008); // Extend the selection.
```

To find out where the user is typing, combine `getCurrentOffset()` with `isAsciiViewActive()` and `isCaretAtSecondDigit()`.

Call `hexView.dispose()` when you no longer need the view.

## Keyboard

| Key | Action |
|---|---|
| Arrow keys, Page Up, Page Down | Move the caret |
| Home, End | Move the caret to the start or the end of the row |
| Ctrl + Home, Ctrl + End | Move the caret to the start or the end of the data |
| Shift + the keys above, Shift + click | Extend the selection |
| Tab | Switch between the hex and ASCII views |
| 0–9, A–F | Edit the data in the hex view |
| Any Latin-1 character | Edit the data in the ASCII view |
| Delete, Backspace | Delete the selection or a single byte in insert mode |

## Development

| Command | Description |
|---|---|
| `./gradlew build` | Build the JAR files and run the tests |
| `./gradlew test` | Run the tests only |
| `./gradlew runSample` | Start the [sample application](sample/tv/porst/jhexview/sample/Main.java) |

Bug reports and pull requests are welcome on [GitHub](https://github.com/sporst/JHexView/issues).

## License

JHexView is licensed under the [GNU General Public License 2.0](LICENSE).

Created by [Sebastian Porst](https://github.com/sporst).
