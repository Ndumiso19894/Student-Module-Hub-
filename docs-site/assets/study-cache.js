(function(){
 const DB_NAME="scholentra-study-cache",STORE="entries",VERSION=1,MAX_AGE=12*60*60*1000;
 let dbPromise;
 function openDb(){if(!("indexedDB" in window))return Promise.resolve(null);if(!dbPromise)dbPromise=new Promise(resolve=>{try{const request=indexedDB.open(DB_NAME,VERSION);request.onupgradeneeded=()=>{const db=request.result;if(!db.objectStoreNames.contains(STORE))db.createObjectStore(STORE,{keyPath:"key"})};request.onsuccess=()=>resolve(request.result);request.onerror=()=>resolve(null);request.onblocked=()=>resolve(null)}catch(_){resolve(null)}});return dbPromise}
 async function get(key){const db=await openDb();if(!db)return null;return new Promise(resolve=>{try{const tx=db.transaction(STORE,"readonly"),request=tx.objectStore(STORE).get(key);request.onsuccess=()=>{const row=request.result;resolve(row&&Date.now()-row.savedAt<=MAX_AGE?row.value:null)};request.onerror=()=>resolve(null)}catch(_){resolve(null)}})}
 async function set(key,value){const db=await openDb();if(!db)return false;return new Promise(resolve=>{try{const tx=db.transaction(STORE,"readwrite");tx.objectStore(STORE).put({key,value,savedAt:Date.now()});tx.oncomplete=()=>resolve(true);tx.onerror=()=>resolve(false);tx.onabort=()=>resolve(false)}catch(_){resolve(false)}})}
 window.ScholentraStudyCache={get,set,maxAge:MAX_AGE};
})();
