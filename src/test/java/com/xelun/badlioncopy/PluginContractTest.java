package com.xelun.badlioncopy;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import junit.framework.TestCase;

/** Offline checks for payload parsing and the packaged plugin descriptor. */
public final class PluginContractTest extends TestCase {
   public void testWindowsJsonPathIsDecoded() throws Exception {
      String argument = "{\"path\":\"C:\\\\Users\\\\Alice\\\\shots\\\\screenshot.png\"}";
      assertEquals(
            "C:\\Users\\Alice\\shots\\screenshot.png",
            ClipboardCopy.extractPath(argument));
   }

   public void testLegacyPlainPathIsAccepted() throws Exception {
      assertEquals("C:\\shots\\test.png", ClipboardCopy.extractPath("C:\\shots\\test.png"));
   }

   public void testMissingPathIsRejected() {
      try {
         ClipboardCopy.extractPath("{\"name\":\"test.png\"}");
         fail("JSON without a path field must be rejected");
      } catch (IOException expected) {
         assertTrue(expected.getMessage().contains("path"));
      }
   }

   public void testDescriptorUsesReleaseNameAndStableId() throws Exception {
      InputStream input = PluginContractTest.class.getClassLoader().getResourceAsStream("plugin.json");
      assertNotNull("plugin.json must be packaged at the JAR root", input);
      ByteArrayOutputStream buffer = new ByteArrayOutputStream();
      byte[] chunk = new byte[4096];
      int read;
      try {
         while ((read = input.read(chunk)) >= 0) {
            buffer.write(chunk, 0, read);
         }
      } finally {
         input.close();
      }
      String json = new String(buffer.toByteArray(), StandardCharsets.UTF_8);
      assertTrue(json.contains("\"id\": \"badlion-screenshot-copy\""));
      assertTrue(json.contains("\"name\": \"Badlion Screenshot COPY fix\""));
      assertTrue(json.contains("\"entry\": \"com.xelun.badlioncopy.CopyPlugin\""));
   }
}
