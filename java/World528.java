package cooking.engine;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.CRC32C;

/** One authoritative session. A portable item contains only a revocable handle, never a copy of the food. */
public final class World528 {
    public enum Tool { HAND, TONGS, LADLE, KNIFE }
    public record Pos(int x,int y,int z) { String chunk(){return (x>>4)+","+(z>>4);} }
    public record Item(UUID handle,String owner,CookingEngine.Part part) {}
    public record View(long revision,Map<String,Pos> blocks,List<Item> items,Set<String> pausedChunks) {}
    private record Key(String vessel,String token) {}
    private record Held(UUID id,String owner) {}
    private static final String HAND="inventory";
    private static final int MAGIC=0x574c4435, MAX=8*1024*1024;
    private final CookingEngine.Session session;
    private final Map<String,Pos> blocks=new LinkedHashMap<>();
    private final Map<Key,Held> custody=new LinkedHashMap<>();
    private final Set<String> paused=new TreeSet<>();
    private long revision;

    private World528(CookingEngine.Session session){this.session=session;}
    public static World528 open()throws Exception{
        var s=CookingEngine.open();s.use(HAND,"plate");return new World528(s);
    }
    public synchronized long revision(){return revision;}
    private void check(long expected){if(expected!=revision)throw new SharedKitchen.StaleRevisionException(expected,revision);}
    private static void require(boolean ok){if(!ok)throw new IllegalArgumentException("invalid custody, tool or location");}
    private void active(String block){require(blocks.containsKey(block)&&!session.suspended(block));}
    private Key find(UUID handle){
        for(var e:custody.entrySet())if(e.getValue().id.equals(handle))return e.getKey();
        throw new IllegalArgumentException("unknown or spent item");
    }
    private UUID issue(Key key,String owner){
        var h=new Held(UUID.randomUUID(),owner);custody.put(key,h);return h.id;
    }
    private static Key key(CookingEngine.Part p){return new Key(p.vessel(),p.token());}
    private List<CookingEngine.Part> parts(){
        var all=new ArrayList<>(session.snapshot().parts());all.addAll(session.parked(""));return all;
    }
    public synchronized View view(){
        var items=new ArrayList<Item>();
        for(var p:parts()){var h=custody.get(key(p));items.add(new Item(h.id,h.owner,p));}
        return new View(revision,Map.copyOf(blocks),List.copyOf(items),Set.copyOf(paused));
    }
    public synchronized void placeBlock(String id,Pos pos,String device,long expected){
        check(expected);require(pos!=null&&!blocks.containsValue(pos)&&!paused.contains(pos.chunk()));
        session.use(id,device);blocks.put(id,pos);revision++;
    }
    public synchronized UUID add(String block,String food,double grams,long expected){
        check(expected);active(block);require(food!=null&&food.matches("[A-Za-z0-9_]+"));
        var frame=session.executeAt(block,"add "+food+" "+grams);
        var target=new Key(block,"main");
        for(var p:frame.parts())if(!custody.containsKey(key(p))){target=key(p);break;}
        revision++;return issue(target,"");
    }
    private UUID move(Key src,String to,String owner,Tool tool){
        boolean liquid=src.token.equals("main");
        require(tool==Tool.HAND||tool==(liquid?Tool.LADLE:Tool.TONGS));
        session.executeAt(src.vessel,"portion "+src.token+" "+to+" 1");
        custody.remove(src);revision++;
        // A merged liquid replaces both former handles with one handle for the entire bath.
        return issue(new Key(to,src.token),owner);
    }
    public synchronized UUID transfer(UUID id,String from,String to,Tool tool,long expected){
        check(expected);active(from);active(to);var src=find(id);require(src.vessel.equals(from));return move(src,to,"",tool);
    }
    public synchronized UUID pickup(UUID id,String player,long expected){
        check(expected);var src=find(id);active(src.vessel);
        require(player!=null&&player.matches("[A-Za-z0-9_-]{1,64}")&&!src.token.equals("main"));
        return move(src,HAND,player,Tool.HAND);
    }
    public synchronized UUID drop(UUID id,String player,String block,long expected){
        check(expected);active(block);var src=find(id);require(src.vessel.equals(HAND)&&custody.get(src).owner.equals(player));
        return move(src,block,"",Tool.HAND);
    }
    public synchronized void slice(UUID id,Tool tool,String cut,int count,double mm,long expected){
        check(expected);var src=find(id);active(src.vessel);require(tool==Tool.KNIFE&&cut!=null&&cut.matches("[a-z]+"));
        var frame=session.executeAt(src.vessel,"slice "+src.token+" "+cut+" "+count+" "+mm);
        custody.remove(src);
        for(var p:frame.parts())if(!custody.containsKey(key(p)))issue(key(p),"");
        revision++;
    }
    public synchronized void blockAction(String block,String command,long expected){
        check(expected);active(block);
        require(command!=null&&Set.of("burn","off","gear","lid","flip","capacity").contains(command.strip().split("\\s+",2)[0]));
        session.executeAt(block,command);revision++;
    }
    public synchronized void tick(int ticks,long expected){
        check(expected);require(ticks>0&&ticks<=72000);
        if(blocks.keySet().stream().allMatch(session::suspended))return;
        session.tick(ticks);
        if(!custody.isEmpty()){
            var live=new HashSet<Key>();for(var p:parts())live.add(key(p));
            custody.keySet().retainAll(live);
        }
        revision++;
    }
    private void suspend(String chunk,boolean on,long expected){
        check(expected);require(paused.contains(chunk)!=on);
        var names=new StringJoiner(",");blocks.forEach((id,pos)->{if(pos.chunk().equals(chunk))names.add(id);});
        require(names.length()>0);session.execute("suspend "+names+(on?" on":" off"));
        if(on)paused.add(chunk);else paused.remove(chunk);revision++;
    }
    public synchronized void pauseChunk(String chunk,long expected){suspend(chunk,true,expected);}
    public synchronized void resumeChunk(String chunk,long expected){suspend(chunk,false,expected);}

    public synchronized byte[] snapshot()throws IOException{
        var bytes=new ByteArrayOutputStream();var crc=new CRC32C();
        var out=new DataOutputStream(new java.util.zip.CheckedOutputStream(bytes,crc));
        out.writeInt(MAGIC);out.writeInt(1);out.writeLong(revision);
        byte[] nbt=SessionNbt.write(session);out.writeInt(nbt.length);out.write(nbt);
        out.writeInt(blocks.size());
        for(var e:blocks.entrySet()){
            out.writeUTF(e.getKey());var p=e.getValue();out.writeInt(p.x);out.writeInt(p.y);out.writeInt(p.z);
        }
        out.writeInt(custody.size());
        for(var e:custody.entrySet()){
            out.writeUTF(e.getKey().vessel);out.writeUTF(e.getKey().token);var h=e.getValue();
            out.writeLong(h.id.getMostSignificantBits());out.writeLong(h.id.getLeastSignificantBits());out.writeUTF(h.owner);
        }
        if(bytes.size()>MAX-4)throw new IOException("world too large");
        out.writeInt((int)crc.getValue());return bytes.toByteArray();
    }
    public static World528 restore(byte[] bytes)throws IOException{
        if(bytes==null||bytes.length<24||bytes.length>MAX)throw new IOException("invalid world length");
        int n=bytes.length-4;var crc=new CRC32C();crc.update(bytes,0,n);
        if(java.nio.ByteBuffer.wrap(bytes,n,4).getInt()!=(int)crc.getValue())throw new IOException("world checksum mismatch");
        var in=new DataInputStream(new ByteArrayInputStream(bytes,0,n));
        try{
            require(in.readInt()==MAGIC&&in.readInt()==1);long rev=in.readLong();int len=in.readInt();
            require(rev>=0&&len>0&&len<=in.available());var w=new World528(SessionNbt.read(in.readNBytes(len)));w.revision=rev;
            var vessels=new HashSet<String>();for(var v:w.session.snapshot().station().vessels())vessels.add(v.name());
            require(vessels.remove(HAND)&&!w.session.suspended(HAND));int count=in.readInt();require(count==vessels.size());
            for(int i=0;i<count;i++){
                String id=in.readUTF();var pos=new Pos(in.readInt(),in.readInt(),in.readInt());
                require(vessels.remove(id)&&!w.blocks.containsValue(pos));w.blocks.put(id,pos);
                if(w.session.suspended(id))w.paused.add(pos.chunk());
            }
            w.blocks.forEach((id,pos)->require(w.session.suspended(id)==w.paused.contains(pos.chunk())));
            var keys=new HashSet<Key>();for(var p:w.parts())keys.add(key(p));var ids=new HashSet<UUID>();
            count=in.readInt();require(count==keys.size());
            for(int i=0;i<count;i++){
                var k=new Key(in.readUTF(),in.readUTF());var id=new UUID(in.readLong(),in.readLong());String owner=in.readUTF();
                require(keys.remove(k)&&ids.add(id));require(k.vessel.equals(HAND)?!k.token.equals("main")&&owner.matches("[A-Za-z0-9_-]{1,64}"):owner.isEmpty());
                w.custody.put(k,new Held(id,owner));
            }
            require(in.available()==0);return w;
        }catch(RuntimeException ex){throw new IOException("invalid world state",ex);}
    }
    public synchronized void save(Path path)throws IOException{
        byte[] data=snapshot();Path parent=path.toAbsolutePath().getParent();Files.createDirectories(parent);
        Path tmp=Files.createTempFile(parent,"world528-",".tmp");
        try{Files.write(tmp,data);Files.move(tmp,path,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);}
        finally{Files.deleteIfExists(tmp);}
    }
    public static World528 load(Path path)throws IOException{
        try(var in=Files.newInputStream(path)){return restore(in.readNBytes(MAX+1));}
    }
}
