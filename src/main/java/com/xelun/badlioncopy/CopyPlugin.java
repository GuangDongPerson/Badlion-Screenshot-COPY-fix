package com.xelun.badlioncopy;

/** Native-injection entry for the Badlion Screenshot COPY fix plugin. */
public final class CopyPlugin {
   private static volatile boolean started;

   private CopyPlugin() {
   }

   public static void runNative() {
      if (started) {
         PluginLog.info("already started; ignoring repeated injection");
         return;
      }
      synchronized (CopyPlugin.class) {
         if (started) {
            return;
         }
         started = true;
      }
      PluginLog.info("ready via jvmti; intercepting XP.run -> dh.copyImage");
      CallerTransformer.warmUp();
   }

   public static byte[] transformBytes(String className, byte[] classBytes) {
      if (classBytes == null || className == null) {
         return null;
      }
      try {
         if ("net/badlion/a/XP".equals(className)) {
            return CallerTransformer.transform(className, classBytes);
         }
         if (!mentionsCopyImage(classBytes)) {
            return null;
         }
         return CallerTransformer.transform(className, classBytes);
      } catch (Throwable error) {
         PluginLog.error("transform failed for " + className, error);
         PluginLog.dump("data/Wrapper-transform-failed.class", classBytes);
         return null;
      }
   }

   private static boolean mentionsCopyImage(byte[] bytes) {
      return contains(bytes, new byte[] {'c', 'o', 'p', 'y', 'I', 'm', 'a', 'g', 'e'})
         && (contains(bytes, ascii("net/badlion/client/Wrapper"))
            || contains(bytes, ascii("net/badlion/a/dh")));
   }

   private static byte[] ascii(String value) {
      byte[] bytes = new byte[value.length()];
      for (int i = 0; i < bytes.length; i++) {
         bytes[i] = (byte) value.charAt(i);
      }
      return bytes;
   }

   private static boolean contains(byte[] haystack, byte[] needle) {
      outer:
      for (int i = 0; i <= haystack.length - needle.length; i++) {
         for (int j = 0; j < needle.length; j++) {
            if (haystack[i + j] != needle[j]) {
               continue outer;
            }
         }
         return true;
      }
      return false;
   }
}
