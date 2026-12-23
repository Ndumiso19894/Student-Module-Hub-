import { createWriteStream } from "node:fs";
import { mkdir, mkdtemp, readFile, writeFile, rm } from "node:fs/promises";
import { tmpdir } from "node:os";
import path from "node:path";
import { spawn } from "node:child_process";

const ROOT = (process.env.MEGA_LIBRARY_ROOT || "student-module-hub").split("/").filter(Boolean).join("/");
const OUTPUT = process.env.THUMBNAIL_OUTPUT_DIR || "thumbnail-output";
const EXISTING_FILE_LIST = process.env.THUMBNAIL_EXISTING_FILES || "thumbnail-existing-files.txt";
const MANIFEST_PATH = path.join(OUTPUT, "thumbnail-manifest.json");
const DRIVE_ROOT_ID = process.env.DRIVE_ROOT_ID || "";
const THUMBNAIL_REMOTE = process.env.THUMBNAIL_REMOTE || "gdrive_imports:Student Module Hub Thumbnails";
const EXTENSIONS = new Set([".pdf",".doc",".docx",".ppt",".pptx",".xls",".xlsx",".csv",".txt",".rtf",".odt",".ods",".odp",".epub",".jpg",".jpeg",".png",".webp",".gif"]);
const SENSITIVE_FILE = /vpn|credential|secret|token|session|password|private.?key/i;
const SENSITIVE_DIRS = new Set(["vpn","config","configs","credential","credentials","secret","secrets","token","tokens","session","sessions","auth"]);
const ACCOUNTS = ["mega3","mega4","mega5","mega6","mega7","mega8","mega9"];
const MAX_RUNTIME_MS = Math.max(60000, Number.parseInt(process.env.THUMBNAIL_MAX_RUNTIME_MS || "19800000", 10) || 19800000);

function run(command,args,timeoutMs=180000) {
  return new Promise((resolve,reject)=>{
    const child=spawn(command,args,{stdio:"inherit"});
    const timer=setTimeout(()=>{child.kill("SIGKILL");reject(new Error(command+" timed out after "+Math.round(timeoutMs/1000)+" seconds"));},timeoutMs);
    child.once("error",e=>{clearTimeout(timer);reject(e);});
    child.once("exit",code=>{clearTimeout(timer);code===0?resolve():reject(new Error(command+" exited with code "+code));});
  });
}
async function capture(command,args,timeoutMs=300000) {
  return new Promise((resolve,reject)=>{
    const child=spawn(command,args,{stdio:["ignore","pipe","inherit"]});
    let out=""; child.stdout.setEncoding("utf8"); child.stdout.on("data",d=>out+=d);
    const timer=setTimeout(()=>{child.kill("SIGKILL");reject(new Error(command+" timed out after "+Math.round(timeoutMs/1000)+" seconds"));},timeoutMs);
    child.once("error",e=>{clearTimeout(timer);reject(e);});
    child.once("exit",code=>{clearTimeout(timer);code===0?resolve(out):reject(new Error(command+" exited with code "+code));});
  });
}
async function main(){
  await mkdir(OUTPUT,{recursive:true});
  let manifest={version:1,files:{}};
  try{manifest=JSON.parse(await readFile(MANIFEST_PATH,"utf8"));}catch{}
  if(!manifest.files||typeof manifest.files!=="object")manifest.files={};
  const existing=new Set((await readFile(EXISTING_FILE_LIST,"utf8").catch(()=>"")).split(/\r?\n/).map(x=>x.trim()).filter(Boolean));
  if(!DRIVE_ROOT_ID)throw new Error("DRIVE_ROOT_ID is missing.");
  const startedAt=Date.now();
  let shouldContinue=false;
  const totals={scanned:0,generated:0,unchanged:0,failed:0,accountsUnavailable:[],accounts:{},hasMore:false};
  for(const account of ACCOUNTS){
    if(shouldContinue) break;
    const a={status:"connecting",scanned:0,generated:0,unchanged:0,failed:0,error:null}; totals.accounts[account]=a;
    try{
      console.log("ACCOUNT START "+account+": verifying rclone remote");
      await capture("rclone",["lsd",account+":"],120000);
      const listing=await capture("rclone",["lsjson",account+":"+ROOT,"--recursive","--files-only","--no-mimetype"],300000);
      const rows=JSON.parse(listing);
      const files=rows.filter(x=>{
        const rel=String(x.Path||x.Name||"").split("/").filter(Boolean).join("/");
        const ext=path.extname(rel).toLowerCase();
        return EXTENSIONS.has(ext)&&!SENSITIVE_FILE.test(rel)&&!rel.split("/").some(part=>SENSITIVE_DIRS.has(part.toLowerCase()))&&Number(x.Size||0)>=0;
      }).map(x=>({...x,relative:String(x.Path||x.Name||"").split("/").filter(Boolean).join("/")}));
      a.status="processing";a.scanned=files.length;totals.scanned+=files.length;
      console.log("SCAN COMPLETE "+account+": "+files.length+" supported files found by rclone.");
      for(let offset=0;offset<files.length;offset+=20){
        const batch=files.slice(offset,offset+20);const pending=[];
        console.log("BATCH START "+account+": "+(offset+1)+"-"+(offset+batch.length)+" of "+files.length);
        for(let i=0;i<batch.length;i++){
          if(Date.now()-startedAt>=MAX_RUNTIME_MS){
            shouldContinue=true;
            console.log("RUNTIME CHECKPOINT: safe time budget reached; saving this batch and continuing in the next workflow run.");
            break;
          }
          const item=batch[i], id=account+"_"+String(item.ID||item.Id||item.Path||item.Name).replace(/[^a-zA-Z0-9_-]/g,"_");
          const outputName=id+".jpg", size=Number(item.Size||0), timestamp=Date.parse(item.ModTime||"")||0;
          const previous=manifest.files[id];
          if(previous&&Number(previous.size)===size&&Number(previous.timestamp)===timestamp&&existing.has(outputName)){a.unchanged++;totals.unchanged++;continue;}
          const work=await mkdtemp(path.join(tmpdir(),"smh-thumb-"));
          const source=path.join(work,"source"+path.extname(item.relative));
          const output=path.resolve(OUTPUT,outputName);
          try{
            console.log("DOWNLOAD START "+account+": "+item.relative);
            await run("rclone",["copyto",account+":"+ROOT+"/"+item.relative,source,"--retries","2","--low-level-retries","5"],300000);
            await run("python3",["scripts/thumbnails/render_thumbnail.py",source,output,path.basename(item.relative)],120000);
            manifest.files[id]={file_name:path.basename(item.relative),relative_path:item.relative,size,timestamp,generated_at:new Date().toISOString()};
            pending.push(outputName);a.generated++;totals.generated++;
            console.log("FILE COMPLETE "+account+": "+item.relative);
          }catch(e){a.failed++;totals.failed++;console.error("FILE FAILED "+account+": "+item.relative+" — "+String(e));}
          finally{await rm(work,{recursive:true,force:true});}
        }
        if(pending.length){
          await writeFile(MANIFEST_PATH,JSON.stringify(manifest,null,2));
          console.log("CHECKPOINT UPLOAD "+account+": "+pending.length+" thumbnails");
          await run("rclone",["--drive-root-folder-id",DRIVE_ROOT_ID,"copy",OUTPUT,THUMBNAIL_REMOTE,"--include","*.jpg","--transfers","4","--checkers","8","--retries","3","--low-level-retries","10","--log-level","INFO"],300000);
          await run("rclone",["--drive-root-folder-id",DRIVE_ROOT_ID,"copyto",MANIFEST_PATH,THUMBNAIL_REMOTE+"/thumbnail-manifest.json"],180000);
          for(const name of pending){existing.add(name);await rm(path.join(OUTPUT,name),{force:true});}
        }
        console.log("BATCH COMPLETE "+account+": "+Math.min(offset+batch.length,files.length)+"/"+files.length);
        if(shouldContinue) break;
      }
      a.status=shouldContinue?"partial":"complete";
    }catch(e){a.status="incomplete";a.error=String(e);totals.accountsUnavailable.push(account+": "+String(e));console.error("ACCOUNT FAILED "+account+": "+String(e));}
  }
  totals.hasMore=shouldContinue||totals.failed>0;
  await writeFile(MANIFEST_PATH,JSON.stringify(manifest,null,2));
  await writeFile(path.join(OUTPUT,"thumbnail-run-summary.json"),JSON.stringify(totals,null,2));
  for(const [name,a] of Object.entries(totals.accounts))console.log("ACCOUNT SUMMARY "+name+": "+JSON.stringify(a));
  if(totals.accountsUnavailable.length)throw new Error("Incomplete account coverage: "+totals.accountsUnavailable.join("; "));
  if(!totals.generated&&!totals.unchanged&&!totals.hasMore)throw new Error("No thumbnails generated or verified.");
  if(totals.failed)console.warn("Some files failed; successful checkpoints remain uploaded.");
  console.log(JSON.stringify(totals,null,2));
}
main().catch(e=>{console.error(e);process.exitCode=1;});
