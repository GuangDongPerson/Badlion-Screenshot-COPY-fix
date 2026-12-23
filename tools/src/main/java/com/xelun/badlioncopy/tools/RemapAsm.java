package com.xelun.badlioncopy.tools;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.commons.ClassRemapper;
import org.objectweb.asm.commons.Remapper;

/**
 * Relocates the plugin's private ASM copy while preserving the bootstrap-visible injected hook.
 *
 * <p>Usage: {@code RemapAsm <unshaded.jar> <release.jar>}.
 */
public final class RemapAsm {
   private static final String FROM = "org/objectweb/asm/";
   private static final String TO = "com/xelun/shaded/asm/";
   private static final String KEEP =
         "org/objectweb/asm/XelunScreenshotHook";

   private RemapAsm() {
   }

   private static final class PrefixRemapper extends Remapper {
      @Override
      public String map(String internalName) {
         if (internalName == null
               || internalName.equals(KEEP)
               || internalName.startsWith(KEEP + "$")
               || !internalName.startsWith(FROM)) {
            return internalName;
         }
         return TO + internalName.substring(FROM.length());
      }
   }

   public static void main(String[] args) throws IOException {
      if (args.length != 2) {
         System.err.println("usage: RemapAsm <unshaded.jar> <release.jar>");
         System.exit(64);
      }
      int moved = rewrite(new File(args[0]), new File(args[1]), new PrefixRemapper());
      System.out.println("relocated " + moved + " ASM classes -> " + args[1]);
   }

   private static int rewrite(File input, File output, Remapper remapper) throws IOException {
      List<String> names = new ArrayList<String>();
      List<byte[]> bodies = new ArrayList<byte[]>();
      int moved = 0;

      ZipFile zip = new ZipFile(input);
      try {
         Enumeration<? extends ZipEntry> entries = zip.entries();
         while (entries.hasMoreElements()) {
            ZipEntry entry = entries.nextElement();
            if (entry.isDirectory()) {
               continue;
            }
            byte[] body = readAll(zip.getInputStream(entry));
            String name = entry.getName();
            if (name.endsWith(".class")) {
               ClassReader reader = new ClassReader(body);
               String own = reader.getClassName();
               String mapped = remapper.map(own);
               ClassWriter writer = new ClassWriter(0);
               reader.accept(new ClassRemapper(writer, remapper), 0);
               body = writer.toByteArray();
               if (!own.equals(mapped)) {
                  name = mapped + ".class";
                  moved++;
               }
            }
            names.add(name);
            bodies.add(body);
         }
      } finally {
         zip.close();
      }

      File parent = output.getAbsoluteFile().getParentFile();
      if (parent != null && !parent.isDirectory() && !parent.mkdirs()) {
         throw new IOException("cannot create output directory: " + parent);
      }
      File temporary = new File(parent, output.getName() + ".tmp");
      ZipOutputStream archive = new ZipOutputStream(new FileOutputStream(temporary));
      try {
         for (int i = 0; i < names.size(); i++) {
            ZipEntry entry = new ZipEntry(names.get(i));
            entry.setTime(0L);
            archive.putNextEntry(entry);
            archive.write(bodies.get(i));
            archive.closeEntry();
         }
      } finally {
         archive.close();
      }
      if (output.exists() && !output.delete()) {
         temporary.delete();
         throw new IOException("cannot replace " + output);
      }
      if (!temporary.renameTo(output)) {
         temporary.delete();
         throw new IOException("cannot move temporary archive to " + output);
      }
      return moved;
   }

   private static byte[] readAll(InputStream input) throws IOException {
      ByteArrayOutputStream buffer = new ByteArrayOutputStream(8192);
      try {
         byte[] chunk = new byte[8192];
         int read;
         while ((read = input.read(chunk)) > 0) {
            buffer.write(chunk, 0, read);
         }
      } finally {
         input.close();
      }
      return buffer.toByteArray();
   }
}
