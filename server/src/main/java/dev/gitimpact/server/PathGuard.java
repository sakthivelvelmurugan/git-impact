package dev.gitimpact.server;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
final class PathGuard {
 private PathGuard(){}
 static Path resolve(Path root,Path requested){
  try{
   Path realRoot=root.toAbsolutePath().normalize().toRealPath();
   Path real=requested.toAbsolutePath().normalize().toRealPath();
   if(!Files.isDirectory(real)||!real.startsWith(realRoot))throw new IllegalArgumentException("repository must be an existing directory under the configured import root");
   return real;
  }catch(IOException e){throw new IllegalArgumentException("repository path cannot be resolved safely");}
 }
}