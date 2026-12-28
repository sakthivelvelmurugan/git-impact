package dev.gitimpact.server;
import dev.gitimpact.core.History;
import dev.gitimpact.core.ImpactReport;
import dev.gitimpact.git.GitHistory;
import org.eclipse.jgit.lib.*;
import org.eclipse.jgit.storage.file.FileRepositoryBuilder;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.nio.file.*;
import java.util.*;

@Service
public class SnapshotService {
 private final JdbcTemplate db; private final Path root; private final dev.gitimpact.core.CoChangeEngine engine=new dev.gitimpact.core.CoChangeEngine();
 public SnapshotService(JdbcTemplate db,@Value("${gitimpact.import-root:.}")String root){this.db=db;this.root=Path.of(root).toAbsolutePath().normalize();db.execute("create table if not exists gi_meta(id boolean primary key default true,repository text not null,revision text not null,imported_at timestamptz not null default now());create table if not exists gi_commits(id text primary key,committed_at timestamptz not null,subject text not null);create table if not exists gi_paths(commit_id text not null references gi_commits(id) on delete cascade,path text not null,primary key(commit_id,path));create table if not exists gi_files(path text primary key)");}
 @Transactional public ApiModels.ImportResponse importRepository(ApiModels.ImportRequest r)throws Exception{
  if(r==null||r.path()==null||r.path().isBlank())throw new IllegalArgumentException("path is required");
  Path p=Path.of(r.path()).toAbsolutePath().normalize();
  try {
   Path realRoot=root.toRealPath();
   p=p.toRealPath();
   if(!p.startsWith(realRoot)||!Files.isDirectory(p))throw new IllegalArgumentException("repository must be an existing directory under the configured import root");
  } catch(java.io.IOException e) {
   throw new IllegalArgumentException("repository path cannot be resolved safely");
  }
  try(Repository repo=new FileRepositoryBuilder().setWorkTree(p.toFile()).findGitDir(p.toFile()).build()){
   ObjectId head=repo.resolve(r.revision()==null||r.revision().isBlank()?"HEAD":r.revision());
   if(head==null)throw new IllegalArgumentException("revision could not be resolved");
   History h=GitHistory.read(repo,head);
   db.update("delete from gi_meta");db.update("delete from gi_files");db.update("delete from gi_commits");
   h.files().forEach(f->db.update("insert into gi_files(path) values(?)",f));
   h.changes().forEach(c->{db.update("insert into gi_commits(id,committed_at,subject) values(?,?,?)",c.commit().id(),c.commit().committedAt(),c.commit().subject());c.paths().forEach(f->db.update("insert into gi_paths(commit_id,path) values(?,?)",c.commit().id(),f));});
   db.update("insert into gi_meta(repository,revision) values(?,?)",p.toString(),head.name());
   return new ApiModels.ImportResponse(p.toString(),head.name(),h.changes().size(),h.files().size());
  }
 }
 public Map<String,Object> snapshot(){List<Map<String,Object>>m=db.queryForList("select repository,revision,imported_at from gi_meta");return Map.of("meta",m.isEmpty()?Map.of():m.getFirst(),"files",count("gi_files"),"commits",count("gi_commits"));}
 private int count(String t){return db.queryForObject("select count(*) from "+t,Integer.class);}
 public List<ApiModels.FileRow> files(String q){return db.query("select path from gi_files where path ilike ? order by path limit 200",(rs,n)->new ApiModels.FileRow(rs.getString(1)),"%"+(q==null?"":q.trim())+"%");}
 public List<ApiModels.CommitRow> commits(int off,int lim){List<ApiModels.CommitRow>out=new ArrayList<>();db.query("select id,committed_at,subject from gi_commits order by committed_at desc limit ? offset ?",rs->{String id=rs.getString(1);List<String>ps=db.query("select path from gi_paths where commit_id=? order by path",(r,n)->r.getString(1),id);out.add(new ApiModels.CommitRow(id,rs.getTimestamp(2).toInstant().toString(),rs.getString(3),ps));},Math.min(Math.max(lim,1),200),Math.max(off,0));return out;}
 public ImpactReport impact(List<String> input){List<History.Commit>cs=db.query("select id,committed_at,subject from gi_commits order by committed_at desc",(rs,n)->new History.Commit(rs.getString(1),rs.getTimestamp(2).toInstant(),rs.getString(3)));List<History.Change>changes=new ArrayList<>();for(var c:cs){List<String>ps=db.query("select path from gi_paths where commit_id=?",(rs,n)->rs.getString(1),c.id());changes.add(new History.Change(c,Set.copyOf(ps)));}Set<String>files=new HashSet<>(db.query("select path from gi_files",(rs,n)->rs.getString(1)));return engine.analyze(new History(revision(),changes,files),Set.copyOf(input==null?List.of():input));}
 private String revision(){List<String>x=db.query("select revision from gi_meta",(rs,n)->rs.getString(1));return x.isEmpty()?"none":x.getFirst();}
}