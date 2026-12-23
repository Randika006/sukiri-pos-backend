package com.sukiri.pos.service.impl;

import com.sukiri.pos.exceptions.InvalidFieldException;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Iterator;
import java.util.Set;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import javax.imageio.stream.MemoryCacheImageInputStream;

/**
 * Turns an upload into a small JPEG. The picture is drawn afresh, so nothing else in the file is kept, such as the place
 * where a photo was taken or content that only pretends to be a picture.
 */
final class PhotoConverter {

	static final int LONGEST_SIDE = 800;

	/** A tiny file can claim a huge size, which would fill the memory. */
	private static final long MOST_PIXELS = 25_000_000;

	private static final Set<String> FORMATS = Set.of("JPEG", "png");

	private PhotoConverter() {
	}

	static byte[] toSmallJpeg(byte[] upload) {
		BufferedImage picture = read(upload);
		double scale = Math.min(1, (double) LONGEST_SIDE / Math.max(picture.getWidth(), picture.getHeight()));
		int width = Math.max(1, (int) Math.round(picture.getWidth() * scale));
		int height = Math.max(1, (int) Math.round(picture.getHeight() * scale));
		// Halving first keeps fine detail smooth.
		while (picture.getWidth() / 2 >= width && picture.getHeight() / 2 >= height) {
			picture = draw(picture, picture.getWidth() / 2, picture.getHeight() / 2);
		}
		ByteArrayOutputStream jpeg = new ByteArrayOutputStream();
		try {
			ImageIO.write(draw(picture, width, height), "jpg", jpeg);
		}
		catch (IOException exception) {
			throw new UncheckedIOException(exception);
		}
		return jpeg.toByteArray();
	}

	private static BufferedImage read(byte[] upload) {
		try (ImageInputStream input = new MemoryCacheImageInputStream(new ByteArrayInputStream(upload))) {
			Iterator<ImageReader> readers = ImageIO.getImageReaders(input);
			if (!readers.hasNext()) {
				throw notUsable();
			}
			ImageReader reader = readers.next();
			try {
				if (!FORMATS.contains(reader.getFormatName())) {
					throw notUsable();
				}
				reader.setInput(input, true, true);
				if ((long) reader.getWidth(0) * reader.getHeight(0) > MOST_PIXELS) {
					throw new InvalidFieldException("image", "This picture is too large. Use one of up to 25 megapixels.");
				}
				return reader.read(0);
			}
			finally {
				reader.dispose();
			}
		}
		catch (InvalidFieldException exception) {
			throw exception;
		}
		catch (IOException | RuntimeException exception) {
			// Damaged files fail in many ways.
			throw notUsable();
		}
	}

	/** On white, because a JPEG cannot be see-through */
	private static BufferedImage draw(BufferedImage picture, int width, int height) {
		BufferedImage drawn = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
		Graphics2D graphics = drawn.createGraphics();
		graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
		graphics.drawImage(picture, 0, 0, width, height, Color.WHITE, null);
		graphics.dispose();
		return drawn;
	}

	private static InvalidFieldException notUsable() {
		return new InvalidFieldException("image", "This file is not a picture that can be used. Choose a JPEG or PNG.");
	}

}
