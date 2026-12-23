package com.xelun.badlioncopy;

import java.awt.Image;
import java.awt.Toolkit;
import java.awt.datatransfer.Clipboard;
import java.awt.datatransfer.ClipboardOwner;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.Transferable;
import java.awt.datatransfer.UnsupportedFlavorException;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import javax.imageio.ImageIO;

/** Decodes the screenshot and writes it directly to the Windows clipboard from the game JVM. */
public final class ClipboardCopy {
   private static final byte[] PNG_SIGNATURE = {
      (byte) 0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a
   };

   private ClipboardCopy() {
   }

   public static boolean copy(String rawPath) {
      try {
         File file = validate(rawPath);
         BufferedImage image = ImageIO.read(file);
         if (image == null || image.getWidth() <= 0 || image.getHeight() <= 0) {
            throw new IOException("image decoder returned no pixels");
         }

         Clipboard clipboard = Toolkit.getDefaultToolkit().getSystemClipboard();
         Throwable lastError = null;
         for (int attempt = 0; attempt < 60; attempt++) {
            try {
               clipboard.setContents(new ImageTransferable(image), new ClipboardOwner() {
                  @Override
                  public void lostOwnership(Clipboard ignored, Transferable contents) {
                     // Nothing to release: the image is a regular BufferedImage.
                  }
               });
               PluginLog.info("copied " + file.getAbsolutePath() + " (" + image.getWidth() + "x"
                  + image.getHeight() + ")");
               return true;
            } catch (IllegalStateException busy) {
               lastError = busy;
               Thread.sleep(50L);
            }
         }
         throw new IllegalStateException("system clipboard stayed busy", lastError);
      } catch (Throwable error) {
         PluginLog.error("copy failed for " + String.valueOf(rawPath), error);
         return false;
      }
   }

   /** Badlion passes {"path":"..."} through its wrapper interface. */
   public static boolean copyArgument(String argument) {
      try {
         return copy(extractPath(argument));
      } catch (Throwable error) {
         PluginLog.error("cannot parse screenshot argument " + String.valueOf(argument), error);
         return false;
      }
   }

   static String extractPath(String argument) throws IOException {
      if (argument == null) {
         throw new IOException("screenshot argument is null");
      }
      String text = argument.trim();
      if (!text.startsWith("{")) {
         return text;
      }
      int key = text.indexOf("\"path\"");
      if (key < 0) {
         throw new IOException("JSON argument has no path field");
      }
      int colon = text.indexOf(':', key + 6);
      if (colon < 0) {
         throw new IOException("JSON path field has no value");
      }
      int quote = colon + 1;
      while (quote < text.length() && Character.isWhitespace(text.charAt(quote))) {
         quote++;
      }
      int end = parseJsonString(text, quote);
      char[] value = new char[end - quote - 1];
      int out = 0;
      for (int i = quote + 1; i < end - 1; i++) {
         char c = text.charAt(i);
         if (c != '\\') {
            value[out++] = c;
            continue;
         }
         if (++i >= end - 1) {
            throw new IOException("unterminated JSON escape");
         }
         char escaped = text.charAt(i);
         switch (escaped) {
            case '"':
            case '\\':
            case '/':
               value[out++] = escaped;
               break;
            case 'b':
               value[out++] = '\b';
               break;
            case 'f':
               value[out++] = '\f';
               break;
            case 'n':
               value[out++] = '\n';
               break;
            case 'r':
               value[out++] = '\r';
               break;
            case 't':
               value[out++] = '\t';
               break;
            case 'u':
               if (i + 4 >= end - 1) {
                  throw new IOException("short JSON unicode escape");
               }
               int code = 0;
               for (int j = 0; j < 4; j++) {
                  int digit = Character.digit(text.charAt(++i), 16);
                  if (digit < 0) {
                     throw new IOException("invalid JSON unicode escape");
                  }
                  code = (code << 4) | digit;
               }
               value[out++] = (char) code;
               break;
            default:
               throw new IOException("unsupported JSON escape: \\" + escaped);
         }
      }
      return new String(value, 0, out);
   }

   private static int parseJsonString(String text, int quote) throws IOException {
      if (quote >= text.length() || text.charAt(quote) != '"') {
         throw new IOException("JSON path is not a string");
      }
      boolean escaped = false;
      for (int i = quote + 1; i < text.length(); i++) {
         char c = text.charAt(i);
         if (escaped) {
            escaped = false;
         } else if (c == '\\') {
            escaped = true;
         } else if (c == '"') {
            return i + 1;
         }
      }
      throw new IOException("unterminated JSON string");
   }

   private static File validate(String rawPath) throws IOException {
      if (rawPath == null || rawPath.trim().isEmpty()) {
         throw new IOException("screenshot path is empty");
      }
      File file = new File(rawPath);
      if (!file.isFile()) {
         throw new IOException("screenshot file does not exist: " + file);
      }
      byte[] signature = new byte[PNG_SIGNATURE.length];
      try (InputStream in = new FileInputStream(file)) {
         int offset = 0;
         while (offset < signature.length) {
            int read = in.read(signature, offset, signature.length - offset);
            if (read < 0) {
               throw new IOException("screenshot is too short");
            }
            offset += read;
         }
      }
      for (int i = 0; i < PNG_SIGNATURE.length; i++) {
         if (signature[i] != PNG_SIGNATURE[i]) {
            throw new IOException("screenshot is not a PNG file");
         }
      }
      return file.getAbsoluteFile();
   }

   private static final class ImageTransferable implements Transferable {
      private final Image image;

      private ImageTransferable(Image image) {
         this.image = image;
      }

      @Override
      public DataFlavor[] getTransferDataFlavors() {
         return new DataFlavor[] {DataFlavor.imageFlavor};
      }

      @Override
      public boolean isDataFlavorSupported(DataFlavor flavor) {
         return DataFlavor.imageFlavor.equals(flavor);
      }

      @Override
      public Object getTransferData(DataFlavor flavor)
            throws UnsupportedFlavorException {
         if (!DataFlavor.imageFlavor.equals(flavor)) {
            throw new UnsupportedFlavorException(flavor);
         }
         return image;
      }
   }
}
