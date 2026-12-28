package dev.gitimpact.server;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import java.util.Map;
@RestController @RequestMapping("/api") @CrossOrigin(origins="http://localhost:5173")
public class ApiController {
 private final SnapshotService snapshots;
 public ApiController(SnapshotService snapshots){this.snapshots=snapshots;}
 @GetMapping("/health") public Map<String,String> health(){return Map.of("status","ok");}
 @GetMapping("/snapshot") public Map<String,Object> snapshot(){return snapshots.snapshot();}
 @GetMapping("/files") public List<ApiModels.FileRow> files(@RequestParam(defaultValue="")String q){return snapshots.files(q);}
 @GetMapping("/commits") public List<ApiModels.CommitRow> commits(@RequestParam(defaultValue="0")int offset,@RequestParam(defaultValue="50")int limit){return snapshots.commits(offset,limit);}
 @PostMapping("/import") public ApiModels.ImportResponse importRepo(@RequestBody ApiModels.ImportRequest r)throws Exception{return snapshots.importRepository(r);}
 @PostMapping("/impact") public Object impact(@RequestBody ApiModels.ImpactRequest r){return snapshots.impact(r.paths());}
 @ExceptionHandler(IllegalArgumentException.class) @ResponseStatus(HttpStatus.BAD_REQUEST) Map<String,String> bad(IllegalArgumentException e){return Map.of("error",e.getMessage());}
 @ExceptionHandler(Exception.class) @ResponseStatus(HttpStatus.INTERNAL_SERVER_ERROR) Map<String,String> fail(Exception e){return Map.of("error","operation failed: "+e.getClass().getSimpleName());}
}