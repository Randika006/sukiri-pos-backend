package com.sukiri.pos.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import com.sukiri.pos.entity.User;
import com.sukiri.pos.security.CurrentUser;
import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Map;
import java.util.UUID;
import java.util.zip.CRC32;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpMethod;
import org.springframework.mock.web.MockHttpServletResponse;

class ItemImageApiTests extends OrderApiTestBase {

	private static byte[] picture(String format, int width, int height, int type) throws IOException {
		BufferedImage picture = new BufferedImage(width, height, type);
		if (type == BufferedImage.TYPE_INT_RGB) {
			picture.createGraphics().fillRect(0, 0, width, height);
			for (int x = 0; x < width; x++) {
				picture.setRGB(x, height / 2, Color.RED.getRGB());
			}
		}
		ByteArrayOutputStream file = new ByteArrayOutputStream();
		assertThat(ImageIO.write(picture, format, file)).isTrue();
		return file.toByteArray();
	}

	private Reply upload(User user, byte[] file) throws Exception {
		entityManager.clear();
		MockHttpServletResponse response = mvc
			.perform(multipart(HttpMethod.PUT, "/api/items/" + kottu.getId() + "/image").file("image", file)
				.with(authentication(CurrentUser.authenticationOf(user))))
			.andReturn()
			.getResponse();
		entityManager.clear();
		return new Reply(response.getStatus(), response.getContentAsString());
	}

	/** As a browser asks for a picture, without a login */
	private MockHttpServletResponse image(String id) throws Exception {
		entityManager.clear();
		return mvc.perform(get("/api/item-images/" + id)).andReturn().getResponse();
	}

	private int stored() {
		return jdbc.queryForObject("SELECT COUNT(*) FROM item_image", Integer.class);
	}

	@Test
	void showsASmallJpegOnTheMenu() throws Exception {
		assertThat(read("/api/items/" + kottu.getId()).<Object>read("$.imageId")).isNull();
		String id = upload(admin, picture("jpg", 2000, 1000, BufferedImage.TYPE_INT_RGB)).expect(200).read("$.imageId");
		assertThat(read("/api/items/" + kottu.getId()).<String>read("$.imageId")).isEqualTo(id);

		MockHttpServletResponse image = image(id);
		assertThat(image.getStatus()).isEqualTo(200);
		assertThat(image.getContentType()).isEqualTo("image/jpeg");
		assertThat(image.getHeader("Cache-Control")).contains("immutable");
		BufferedImage shown = ImageIO.read(new ByteArrayInputStream(image.getContentAsByteArray()));
		assertThat(shown.getWidth()).isEqualTo(800);
		assertThat(shown.getHeight()).isEqualTo(400);
	}

	@Test
	void replacesAndRemoves() throws Exception {
		int before = stored();
		String first = upload(admin, picture("jpg", 50, 50, BufferedImage.TYPE_INT_RGB)).expect(200).read("$.imageId");
		String second = upload(admin, picture("png", 50, 50, BufferedImage.TYPE_INT_ARGB)).expect(200).read("$.imageId");
		assertThat(stored()).isEqualTo(before + 1);
		assertThat(image(first).getStatus()).isEqualTo(404);
		// What was see-through is white.
		BufferedImage shown = ImageIO.read(new ByteArrayInputStream(image(second).getContentAsByteArray()));
		assertThat(shown.getRGB(25, 25)).isEqualTo(Color.WHITE.getRGB());

		String path = "/api/items/" + kottu.getId() + "/image";
		assertThat(send(admin, delete(path), null).expect(200).<Object>read("$.imageId")).isNull();
		send(admin, delete(path), null).expect(200);
		assertThat(stored()).isEqualTo(before);
	}

	@Test
	void keepsNothingButThePicture() throws Exception {
		byte[] jpeg = picture("jpg", 50, 50, BufferedImage.TYPE_INT_RGB);
		byte[] hidden = "<script>GPS 7.29,80.63</script>".getBytes(StandardCharsets.US_ASCII);
		byte[] file = Arrays.copyOf(jpeg, jpeg.length + hidden.length);
		System.arraycopy(hidden, 0, file, jpeg.length, hidden.length);

		String id = upload(admin, file).expect(200).read("$.imageId");
		assertThat(new String(image(id).getContentAsByteArray(), StandardCharsets.ISO_8859_1)).doesNotContain("GPS");
	}

	@ParameterizedTest
	@ValueSource(strings = { "", "not a picture", "<svg xmlns='http://www.w3.org/2000/svg'><script/></svg>" })
	void refusesOtherFiles(String content) throws Exception {
		Reply refused = upload(admin, content.getBytes(StandardCharsets.UTF_8)).expect(400, "VALIDATION_FAILED");
		assertThat(refused.<String>read("$.errors[0].field")).isEqualTo("image");
	}

	@Test
	void refusesOtherFormatsAndDamagedFiles() throws Exception {
		upload(admin, picture("gif", 50, 50, BufferedImage.TYPE_INT_RGB)).expect(400);
		byte[] png = picture("png", 50, 50, BufferedImage.TYPE_INT_RGB);
		upload(admin, Arrays.copyOf(png, png.length / 2)).expect(400);
	}

	@Test
	void refusesAnythingThatIsNotAnUpload() throws Exception {
		String path = "/api/items/" + kottu.getId() + "/image";
		send(admin, put(path), Map.of()).expect(415, "REQUEST_NOT_SUPPORTED");
		MockHttpServletResponse noFile = mvc
			.perform(multipart(HttpMethod.PUT, path).with(authentication(CurrentUser.authenticationOf(admin))))
			.andReturn()
			.getResponse();
		assertThat(noFile.getStatus()).isEqualTo(400);
	}

	/** A few bytes that claim 60,000 x 60,000 pixels must not be opened. */
	@Test
	void refusesAHugePictureInASmallFile() throws Exception {
		byte[] png = picture("png", 50, 50, BufferedImage.TYPE_INT_RGB);
		for (int side : new int[] { 16, 20 }) {
			png[side] = 0;
			png[side + 1] = 0;
			png[side + 2] = (byte) (60_000 >> 8);
			png[side + 3] = (byte) 60_000;
		}
		CRC32 check = new CRC32();
		check.update(png, 12, 17);
		for (int i = 0; i < 4; i++) {
			png[29 + i] = (byte) (check.getValue() >> (24 - 8 * i));
		}
		assertThat(upload(admin, png).expect(400).<String>read("$.errors[0].message")).contains("too large");
	}

	@Test
	void onlyAdminsChangePhotos() throws Exception {
		upload(cashier, picture("jpg", 50, 50, BufferedImage.TYPE_INT_RGB)).expect(403, "FORBIDDEN");
		send(delete("/api/items/" + kottu.getId() + "/image"), null).expect(403, "FORBIDDEN");
		assertThat(image(UUID.randomUUID().toString()).getStatus()).isEqualTo(404);
		assertThat(image("nothing").getStatus()).isEqualTo(400);
	}

}
