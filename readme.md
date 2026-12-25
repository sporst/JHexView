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
- Configurable colors and font size, and sharp text on scaled screens

## Requirements

- Java 8 or newer to use the component
- A JDK that can run Gradle 8.14 and compile for Java 8 to build it (tested with JDK 21)
- [splib](https://github.com/sporst/splib), a small helper library

## Try it

```sh
git clone https://github.com/sporst/splib
git clone https://github.com/sporst/JHexView
cd JHexView
./gradlew runSample
```

On Windows, use `gradlew.bat` instead of `./gradlew`. If splib is not next to JHexView, add `-PsplibDir=/path/to/splib`.

## Installation

JHexView is not published to a Maven repository. Build it from source:

```sh
./gradlew build
```

Then add both `build/libs/jhexview.jar` and `build/libs/splib.jar` to the classpath of your application.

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
			hexView.colorize(0, 0, 4, Color.BLACK, Color.ORANGE);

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
- **Loading on demand:** return `false` from `hasData()` while data is missing. The view asks again every second for as long as `keepTrying()` returns `true`.
- **More than 4 GB:** call `hexView.setAddressMode(AddressMode.BIT64)` so that the offsets fit.

### Coloring

`colorize()` colors a fixed range. The first argument is a level from 0 to 9; if ranges overlap, the lowest level wins.

To color bytes by their value, set an `IColormap`. It receives the bytes that are currently visible and an index into them:

```java
// Gray out zero bytes.
hexView.setColormap(new IColormap() {
	@Override
	public boolean colorize(final byte[] visibleData, final long index) {
		return visibleData[(int) index] == 0;
	}

	@Override
	public Color getForegroundColor(final byte[] visibleData, final long index) {
		return Color.LIGHT_GRAY;
	}

	@Override
	public Color getBackgroundColor(final byte[] visibleData, final long index) {
		return null; // Keep the default.
	}
});
```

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

Call `hexView.dispose()` when you no longer need the view.

## Keyboard

| Key | Action |
|---|---|
| Arrow keys, Page Up, Page Down | Move the caret |
| Shift + the keys above | Extend the selection |
| Tab | Switch between the hex and ASCII views |
| 0–9, A–F | Edit the data in the hex view |
| Any Latin-1 character | Edit the data in the ASCII view |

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
