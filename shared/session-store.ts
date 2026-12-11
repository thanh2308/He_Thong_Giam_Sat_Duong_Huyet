/** Serialize native token persistence so late cleanup cannot erase a newer login. */
export interface TokenStorage {
  read:()=>Promise<string|null>;
  write:(token:string)=>Promise<void>;
  remove:()=>Promise<void>;
}
export function createSessionStore(storage:TokenStorage){
  let pending:Promise<void>=Promise.resolve();
  function serialize<T>(operation:()=>Promise<T>):Promise<T>{
    const result=pending.then(operation,operation);
    pending=result.then(()=>undefined,()=>undefined);
    return result;
  }
  return {
    read:()=>serialize(()=>storage.read()),
    set:(token:string)=>serialize(()=>storage.write(token)),
    clear:(expectedToken?:string)=>serialize(async()=>{
      if(expectedToken!==undefined&&await storage.read()!==expectedToken)return;
      await storage.remove();
    })
  };
}
