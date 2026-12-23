package com.xelun.badlioncopy;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** Writes only to this plugin's own logs folder, as required by the plugin contract. */
public final class PluginLog {
   private static final String PLUGIN_ID = "badlion-screenshot-copy";
   private static final Object LOCK = new Object();

   private PluginLog() {
   }

   static File pluginDir() {
      String base = System.getenv("LOCALAPPDATA");
      if (base == null || base.trim().isEmpty()) {
         base = System.getProperty("java.io.tmpdir", ".");
      }
      return new File(base, "Xelun" + File.separator + "plugin" + File.separator + PLUGIN_ID);
   }

   static void info(String message) {
      write("INFO", message, null);
   }

   static void warn(String message) {
      write("WARN", message, null);
   }

   public static void error(String message, Throwable error) {
      write("ERROR", message, error);
   }

   static void dump(String relativePath, byte[] bytes) {
      if (bytes == null) {
         return;
      }
      File target = new File(pluginDir(), relativePath);
      File parent = target.getParentFile();
      if (parent != null && !parent.isDirectory() && !parent.mkdirs()) {
         warn("cannot create diagnostic directory " + parent);
         return;
      }
      try (FileOutputStream out = new FileOutputStream(target)) {
         out.write(bytes);
      } catch (Throwable error) {
         error("cannot write diagnostic " + target, error);
      }
   }

   private static void write(String level, String message, Throwable error) {
      synchronized (LOCK) {
         File dir = new File(pluginDir(), "logs");
         if (!dir.isDirectory() && !dir.mkdirs()) {
            return;
         }
         File file = new File(dir, "plugin.log");
         String time = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSSXXX", Locale.ROOT)
            .format(new Date());
         try (PrintWriter writer = new PrintWriter(new OutputStreamWriter(
               new FileOutputStream(file, true), StandardCharsets.UTF_8))) {
            writer.println(time + " [" + level + "] [badlion-screenshot-copy] " + message);
            if (error != null) {
               error.printStackTrace(writer);
            }
         } catch (Throwable ignored) {
            // Logging must never break the screenshot path.
         }
      }
   }
}
