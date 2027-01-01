(function () {
  const reduced=()=>window.matchMedia?.('(prefers-reduced-motion: reduce)').matches;
  function cooking(words,model,tokens){
    const [op,ids,mode]=words;
    const action=op==='vessel'?'sear':op==='phase'||op==='season'||op==='pan'?mode:op;
    const temp=Number(words.at(-1));
    const boil=/^(boil|simmer|reduce)$/.test(action)&&temp>=90;
    const steam=boil||action==='steam'||action==='simmer'&&temp>=60;
    const smoke=action==='sear'&&temp>=140,oil=action==='fry'||action==='bloom';
    const dissolve=/^(melt|blend|steep|thicken|hydrate|dissolve)$/.test(action);
    const stir=/^(stir|mix|whisk|blend|emulsify)$/.test(action);
    if(!(steam||smoke||oil||dissolve||stir))return;

    // Sample exposed half-block columns, not mesh boxes (one box may cover a whole broth).
    const selected=new Set(ids.split(',')),surface=new Float32Array(1024);
    let x0=32,x1=0,z0=32,z1=0,top=0;
    model.elements.forEach(({from,to},i)=>{
      if(!tokens[i]||!(selected.has(tokens[i])||ids==='all'||op==='mix'))return;
      for(let z=Math.max(0,Math.floor(from[2]*2));z<Math.min(32,to[2]*2);z++)
        for(let x=Math.max(0,Math.floor(from[0]*2));x<Math.min(32,to[0]*2);x++){
          const k=x+32*z;
          surface[k]=Math.max(surface[k],to[1]);
          x0=Math.min(x0,x);x1=Math.max(x1,x);z0=Math.min(z0,z);z1=Math.max(z1,z);
          top=Math.max(top,to[1]);
        }
    });
    if(!top)return;
    const cells=[];
    for(let i=0;i<surface.length;i++)if(surface[i])cells.push(i);
    return {boil,steam,smoke,oil,dissolve,stir,surface,cells,top,
      x:(x0+x1+1)/4,z:(z0+z1+1)/4,r:Math.max(.45,Math.min(x1-x0+1,z1-z0+1)*.18)};
  }
  class PlateView {
    constructor(canvas, onPick) {
      this.canvas = canvas; this.ctx = canvas.getContext('2d'); this.onPick = onPick;
      this.model = null; this.blocks = []; this.images = []; this.pixels = [];
      this.limit = { x: 32, y: 32, z: 32 }; this.angle = -Math.PI / 4; this.tilt = .55; this.scale = 1; this.drag = null;
      this._resize = () => this.draw();
      if (typeof ResizeObserver !== 'undefined') new ResizeObserver(this._resize).observe(canvas);
      else window.addEventListener('resize', this._resize);
      canvas.addEventListener('pointerdown', e => { this.drag = { x:e.clientX, y:e.clientY, moved:false }; canvas.setPointerCapture(e.pointerId); });
      canvas.addEventListener('pointermove', e => { if (!this.drag) return; const dx=e.clientX-this.drag.x,dy=e.clientY-this.drag.y;
        if (Math.abs(dx)+Math.abs(dy)>3) this.drag.moved=true;
        if (this.drag.moved) { this.angle+=dx*.008; this.tilt=Math.max(.12,Math.min(1.25,this.tilt+dy*.008)); this.draw(); }
        this.drag.x=e.clientX; this.drag.y=e.clientY;
      });
      canvas.addEventListener('pointerup', e => { const moved=this.drag&&this.drag.moved; this.drag=null; if (!moved) { const p=this.pick(e.clientX,e.clientY); if(p&&this.onPick)this.onPick(p); } });
      canvas.addEventListener('pointercancel',()=>{this.drag=null;});
      canvas.addEventListener('wheel',e=>{e.preventDefault();this.zoom(Math.exp(-e.deltaY*.001));},{passive:false}); this.draw();
    }
    set(model, blocks, command) {
      this._stop?.();
      this._load(model,blocks);
      this.draw();
      if(!model||!command||reduced())return;
      const effect=cooking(command.trim().split(/\s+/),model,this.blocks);
      if(!effect)return;
      // Script load and history jumps have no source scene. Reuse the full-resolution
      // render and pick buffer, and stop completely after one burst.
      let frame,start;
      const tick=now=>{
        start??=now;
        const t=(now-start)/1500;
        if(t>=1||reduced()){this._stop();return;}
        this.ctx.putImageData(this.frame,0,0);
        this._particles(effect,t);
        frame=requestAnimationFrame(tick);
      };
      this._stop=()=>{
        cancelAnimationFrame(frame);
        this._stop=null;
        this.ctx.putImageData(this.frame,0,0);
      };
      frame=requestAnimationFrame(tick);
    }
    _particles(f,t){
      const {ctx,depth,frame:{width:w,height:h},projection:{cx,cy,s}}=this;
      const fade=Math.min(1,t*8,(1-t)*6),tau=Math.PI*2;
      ctx.save();
      const dot=(x,y,z,r,color,alpha,ring=false)=>{
        if(x*2>=this.limit.x||z*2>=this.limit.z||y*2>=this.limit.y&&this.limit.y<32)return;
        const [u,v,d]=this._project([x,y,z],cx,cy,s);
        if(u<0||u>=w||v<0||v>=h||d+r<depth[Math.floor(v)*w+Math.floor(u)])return;
        const radius=Math.max(.8,r*s);
        ctx.globalAlpha=alpha*fade;
        ctx.beginPath();ctx.arc(u,v,radius,0,tau);
        if(ring){
          ctx.strokeStyle=color;ctx.lineWidth=Math.max(1,radius*.23);ctx.stroke();
          ctx.fillStyle='#fff';ctx.fillRect(u-radius*.52,v-radius*.52,radius*.4,radius*.4);
        }else{ctx.fillStyle=color;ctx.fill();}
      };
      for(let i=0;i<24;i++){
        const a=i*2.39996,k=f.cells[Math.floor(i*.618034%1*f.cells.length)];
        const x=(k%32+.5)/2,z=((k>>5)+.5)/2,y=f.surface[k]+.08;
        const p=(t*2+i*.381966)%1;
        if(f.boil)dot(x,y+p*.36,z,.09+.26*p,'#dffaff',.95*(1-p**4),true);
        if((f.steam||f.smoke)&&i<14){
          const q=(t+i*.381966)%1,drift=q*(.5+Math.sin(a+q*6)*.65);
          dot(x+drift,y+q*4.5,z+q*.45,.2+q*.68,f.smoke?'#514842':'#f2faff',.42*(1-q));
        }
        if(f.oil){
          const dx=x+Math.cos(a)*p*1.8,dz=z+Math.sin(a)*p*1.8,h=y+4*p*(1-p)*(1+i%4*.55);
          dot(dx,h,dz,.14,'#e78f12',1-p**5);
          dot(dx,h+.06,dz,.075,'#fff6a1',1-p**5);
        }
        if(f.dissolve){
          const q=Math.min(1,Math.max(0,t*1.5-i%6*.1));
          dot(x+Math.cos(a)*q,y+1.2*(1-q),z+Math.sin(a)*q,.22*(1-q),'#fff1b3',1-q);
        }
        if(f.stir){
          const theta=t*tau*1.5-i*.09;
          dot(f.x+Math.cos(theta)*f.r,f.top+.25,f.z+Math.sin(theta)*f.r,
            .16-i*.005,'#ffefbc',1-i/24);
        }
      }
      ctx.restore();
    }
    _load(model,blocks) {
      const previous=this.model;
      this.model=model; this.blocks=blocks||[];
      // Frame the full height of raised utensils, keeping the same zoom during section cuts.
      this.top=2.7;
      for(const e of model?.elements||[]){
        const elevation=(e.to[1]-2.7)*Math.cos(.55)+(e.to[0]-e.from[2])*Math.SQRT1_2*Math.sin(.55);
        this.top=Math.max(this.top,elevation);
      }
      this.images=(model?.textures||[]).map((t,i)=>{
        if(t.source&&t.source===previous?.textures[i]?.source)return this.images[i];
        const im=new Image();im.onload=()=>this.draw();im.src=t.source||(t.data&&(t.data.startsWith('data:')?t.data:'data:image/png;base64,'+t.data))||'';return im;
      });
    }
    async transition(fromScene,toScene,command,durationMs,signal) {
      this._stop?.();
      if(signal?.aborted)return false;
      if(!(durationMs>0&&Number.isFinite(durationMs))){this.set(toScene.model,toScene.tokens);return true;}
      if(reduced()){
        // Keep the playback cadence without interpolating any frames.
        return new Promise(resolve=>{
          const finish=done=>{
            clearTimeout(timer);
            signal?.removeEventListener('abort',abort);
            this._stop=null;
            if(done)this.set(toScene.model,toScene.tokens);
            resolve(done);
          };
          const abort=this._stop=()=>finish(false);
          const timer=setTimeout(()=>finish(true),durationMs);
          signal?.addEventListener('abort',abort,{once:true});
        });
      }
      const words=command.trim().split(/\s+/),op=words[0],selected=new Set((words[1]||'').split(','));
      const cutting=/^(knife|cut|slice|shred|carve)$/.test(op)||words[2]==='cut';
      const effect=cooking(words,toScene.model,toScene.tokens);
      const eating=/^(bite|gnaw|eat|slurp)$/.test(op),mixing=effect?.stir||op==='knead';
      const pouring=/^(pour|drip|trickle)$/.test(op)||words[1]==='pour';
      const dropping=op==='drop'||op==='transfer'&&words[1]==='slide';
      const tilt=op==='carve'?(Number(words[3])%360+(words[2]==='julienne'?90:0))*Math.PI/180:words.at(-1)==='z'?Math.PI/2:0;
      const nx=Math.cos(tilt),nz=Math.sin(tilt);
      const low=[Infinity,Infinity,Infinity],high=[-Infinity,-Infinity,-Infinity];
      const old=new Map(),groups=new Map(),moves=[],elements=[],tokens=[];
      const key=(token,e)=>`${token}:${e.from}:${e.to}`;
      const center=(e,k)=>(e.from[k]+e.to[k])/2;
      const smooth=t=>t*t*(3-2*t);
      const clamp=t=>Math.min(1,Math.max(0,t));
      const src=fromScene.model.elements,dst=toScene.model.elements;
      const hasSelection=fromScene.tokens.some(id=>id&&selected.has(id));
      src.forEach((e,i)=>{
        const id=fromScene.tokens[i];
        if(!id)return;
        old.set(key(id,e),e);
        if(!groups.has(id))groups.set(id,[]);
        groups.get(id).push(e);
        if(hasSelection&&!selected.has(id))return;
        for(let k=0;k<3;k++){low[k]=Math.min(low[k],e.from[k]);high[k]=Math.max(high[k],e.to[k]);}
      });
      const cx=groups.size?(low[0]+high[0])/2:8,cz=groups.size?(low[2]+high[2])/2:8;
      this._load(fromScene.model,fromScene.tokens);
      const sourceImages=this.images,sourceTop=this.top;
      this._load(toScene.model,toScene.tokens);
      const targetTop=this.top;
      const blade=e=>cutting&&/^tool_(tip|bevel|edge|blade|spine|bolster|handle|pin|pommel)_/.test(e.name);
      // Only scratch boxes move. Keep the originals (including their masks and UVs) immutable.
      function add(e,id,start,kind,images){
        const box={...e,from:e.from.slice(),to:e.to.slice(),visibleMask:63,images};
        moves.push({box,e,start,kind});
        elements.push(box);tokens.push(id);
      }
      const indices=new Map();
      dst.forEach((e,i)=>{
        if(blade(e))return;
        const id=toScene.tokens[i],group=groups.get(id),same=id&&old.delete(key(id,e));
        const active=id&&(!hasSelection||selected.has(id));
        const added=id&&!group;
        let kind;
        if(active&&mixing)kind='mix';
        else if(active&&(op==='lean'||op==='stackpress'))kind='lean';
        else if(active&&op==='handle')kind='handle';
        else if(dropping&&(added||op==='drop'&&active))kind='drop';
        else if(pouring&&(added||op==='trickle'&&!same&&active))kind='pour';
        else if(cutting&&(added||active))kind='split';
        else if(added&&!eating)kind='fall';
        else if(id&&!same&&!eating)kind='move';
        if(!kind){elements.push(e);tokens.push(id);return;}
        const n=indices.get(id)||0;indices.set(id,n+1);
        add(e,id,same||!group?e:group[n%group.length],kind);
      });
      if(eating&&old.size){
        // A bite can split a long box. Lift only the missing texels, not the entire old box.
        const remaining=new Uint8Array(32**3);
        function cells(e,visit){
          for(let y=e.from[1]*2;y<e.to[1]*2;y++)
            for(let z=e.from[2]*2;z<e.to[2]*2;z++)
              for(let x=e.from[0]*2;x<e.to[0]*2;x++)visit(x,y,z,x+32*z+1024*y);
        }
        dst.forEach((e,i)=>{if(toScene.tokens[i])cells(e,(x,y,z,k)=>remaining[k]=1);});
        for(const e of old.values())cells(e,(x,y,z,k)=>{
          if(remaining[k])return;
          const bit={...e,from:[x/2,y/2,z/2],to:[(x+1)/2,Math.min(e.to[1],(y+1)/2),(z+1)/2]};
          add(bit,null,bit,'eat',sourceImages);
        });
      }
      // Render the intact food until the blade reaches the board.
      const intact=[];
      if(cutting)for(let i=0;i<src.length;i++)if(!blade(src[i]))intact.push({...src[i],images:sourceImages});
      const knife=[];
      if(cutting&&groups.size){
        const half=(Math.abs(nz)*(high[0]-low[0])+Math.abs(nx)*(high[2]-low[2]))/2+.4;
        for(const [a,b,y,h,w,color] of [
          [-half,half,0,1.3,.18,[194,212,220]],
          [half,half+2.6,.6,.65,.58,[117,73,45]]
        ]){
          const count=Math.abs(nx*nz)<1e-6?1:Math.ceil((b-a)*3);
          for(let i=0;i<count;i++){
            const len=(b-a)/count,r=a+(i+.5)*len;
            const x=cx-nz*r,z=cz+nx*r;
            const rx=(Math.abs(nz)*len+Math.abs(nx)*w)/2,rz=(Math.abs(nx)*len+Math.abs(nz)*w)/2;
            const box={from:[x-rx,y,z-rz],to:[x+rx,y+h,z+rz],color};
            knife.push({box,y,h});intact.push(box);elements.push(box);
          }
        }
      }
      const offset=op==='transfer'||op==='take'?5:op==='drop'?2:3;
      const x=op==='trickle'?cx:Number(words[offset])/2||cx,z=op==='trickle'?cz:Number(words[offset+1])/2||cz;
      const height=(op==='transfer'||op==='drop')?Number(words[offset+2])/2:4;
      const angle=Number(words[3])*Math.PI/180;
      const liquid=pouring&&moves.find(m=>m.kind==='pour')?.e;
      const stream=liquid&&{...liquid,from:[x,0,z],to:[x,0,z],visibleMask:63};
      if(stream)elements.push(stream);
      const animate=t=>{
        const u=smooth(t),wave=Math.sin(Math.PI*t),spin=Math.PI*2*u,cos=Math.cos(spin),sin=Math.sin(spin);
        const whole=cutting&&t<.5;
        this._motion=whole?intact:elements;
        this.blocks=whole?[]:tokens;
        this.top=sourceTop+(targetTop-sourceTop)*u;
        for(const {box,y,h} of knife){
          box.from[1]=y+low[1]+(high[1]+2-low[1])*(1-wave);
          box.to[1]=box.from[1]+h;
        }
        if(stream){
          const radius=(op==='trickle'?.075:.18)*wave;
          stream.from[0]=x-radius;stream.to[0]=x+radius;
          stream.from[2]=z-radius;stream.to[2]=z+radius;
          stream.from[1]=liquid.from[1]+height*(1-clamp(t*3)**2);
          stream.to[1]=liquid.from[1]+height*(1-clamp(t*3-2)**2);
        }
        if(!whole)for(const {box,e,start,kind} of moves){
          let dx=0,dy=0,dz=0,size=1,p=u;
          const ex=center(e,0),ez=center(e,2);
          switch(kind){
            case 'split':{
              const f=1-smooth(2*t-1);
              p=1;
              const d=((ex-cx)*nx+(ez-cz)*nz)*.2*f;
              dx=-d*nx;dz=-d*nz;
              dy=f*(op==='shred'?1.6:.3);break;
            }
            case 'mix':dx=(ex-cx)*(cos-1)-(ez-cz)*sin;dz=(ex-cx)*sin+(ez-cz)*(cos-1);dy=wave*(.6+.35*Math.sin(ex+spin));break;
            case 'eat':dx=1.5*u;dy=5*u;size=1-u;break;
            case 'fall':dy=4*(1-t*t);break;
            case 'drop':{
              const sliding=op==='transfer',fall=sliding?t:clamp((t-.28)/.72);
              p=smooth(clamp(t/.55));dy=height*((sliding?1:smooth(clamp(t/.28)))-fall*fall);
              if(start===e){dx=(x-ex)*(1-fall);dz=(z-ez)*(1-fall);}
              break;
            }
            case 'pour':{
              const delay=Math.min(.6,Math.hypot(ex-x,ez-z)*.06+e.from[1]*.012);
              const flow=clamp((t-delay)/(1-delay));
              p=smooth(flow);size=smooth(clamp(flow*1.6));
              dx=(x-ex)*(1-p);dz=(z-ez)*(1-p);dy=height*(1-flow*flow);break;
            }
            case 'lean':{
              const d=wave*(.3+Number(words[2])*.012)*(center(e,1)-low[1])/Math.max(.5,high[1]-low[1]);
              dx=d*Math.cos(angle);dz=d*Math.sin(angle);dy=-d*.35;break;
            }
            case 'handle':dy=wave*.65;dx=wave*.35;break;
          }
          for(let k=0;k<3;k++){
            const delta=k===0?dx:k===1?dy:dz;
            const a=start.from[k]+p*(e.from[k]-start.from[k]),b=start.to[k]+p*(e.to[k]-start.to[k]);
            const inset=(1-size)*(b-a)/2;
            box.from[k]=a+delta+inset;box.to[k]=b+delta-inset;
          }
        }
        this.draw();
        if(effect)this._particles(effect,t);
      };
      return new Promise((resolve,reject)=>{
        let frame,start;
        const finish=(done,error)=>{
          cancelAnimationFrame(frame);
          signal?.removeEventListener('abort',abort);
          this._stop=this._motion=null;
          try{
            if(done){this.blocks=toScene.tokens;this.top=targetTop;}
            else this._load(fromScene.model,fromScene.tokens);
            this.draw();
          }catch(e){reject(e);return;}
          if(error)reject(error);else resolve(done);
        };
        const abort=this._stop=()=>finish(false);
        const tick=now=>{
          start??=now;
          const t=(now-start)/durationMs;
          if(t>=1||reduced()){finish(true);return;}
          try{animate(t);frame=requestAnimationFrame(tick);}catch(e){finish(false,e);}
        };
        signal?.addEventListener('abort',abort,{once:true});
        frame=requestAnimationFrame(tick);
      });
    }
    section(axis,limit) {
      if(!(axis in this.limit)||!Number.isFinite(limit))return;
      // The retained half exposes its positive face. Face it when opening a new cut.
      if(this.limit[axis]===32&&limit<32){
        if(axis==='x'&&Math.sin(this.angle)<.25)this.angle=Math.PI/3;
        if(axis==='z'&&Math.cos(this.angle)<.25)this.angle=-Math.PI/6;
      }
      this.limit[axis]=Math.max(1,Math.min(32,limit));this.draw();
    }
    reset(){this.angle=-Math.PI/4;this.tilt=.55;this.scale=1;this.limit={x:32,y:32,z:32};this.draw();}
    zoom(factor){if(Number.isFinite(factor)&&factor>0){this.scale=Math.max(.2,Math.min(8,this.scale*factor));this.draw();}}
    _tex(index,images=this.images) {
      if(typeof index==='string'&&index[0]==='#')index=Number(index.slice(1));
      if(typeof index==='string'){const i=(this.model.textures||[]).findIndex(t=>t.uuid===index);if(i>=0)index=i;}
      const im=images[Number(index)]||images[0];
      if(im&&im.complete&&im.naturalWidth&&!im._pixels){const c=document.createElement('canvas');c.width=im.naturalWidth;c.height=im.naturalHeight;const x=c.getContext('2d',{willReadFrequently:true});x.drawImage(im,0,0);im._pixels=x.getImageData(0,0,c.width,c.height);}
      return im;
    }
    _project(p,cx,cy,s){const ca=Math.cos(this.angle),sa=Math.sin(this.angle),ct=Math.cos(this.tilt),st=Math.sin(this.tilt),x=p[0]-8,y=p[1]-2.7,z=p[2]-8;return [cx+(x*ca-z*sa)*s,cy+((x*sa+z*ca)*st-y*ct)*s,(x*sa+z*ca)*ct+y*st];}
    draw(){
      const c=this.canvas,ctx=this.ctx;if(!c||!ctx)return;const r=c.getBoundingClientRect(),dpr=this._motion?.6:window.devicePixelRatio||1,w=Math.max(1,r.width||c.width||320),h=Math.max(1,r.height||c.height||240),W=Math.max(1,Math.round(w*dpr)),H=Math.max(1,Math.round(h*dpr));
      if(!this.frame||c.width!==W||c.height!==H){
        c.width=W;c.height=H;this.frame=ctx.createImageData(W,H);
        this.depth=new Float32Array(W*H);this.pixels=new Uint32Array(W*H);
      }
      if(!this.model)return;
      const extra=Math.max(0,this.top-7),fit=Math.min(w*.9/22.63,h*.89/(14+extra));
      const s=fit*this.scale*dpr,cx=W/2,cy=H/2+extra*fit*dpr/2,depth=this.depth,image=this.frame,out=image.data;
      this.projection={cx,cy,s};
      depth.fill(-Infinity);out.fill(0);this.pixels.fill(0);
      const keys=[Math.sin(this.angle)<0?'west':'east','up',Math.cos(this.angle)<0?'north':'south'];
      const layouts={west:[[0,0,0],[0,0,1],[0,1,1],[0,1,0]],east:[[1,0,0],[1,1,0],[1,1,1],[1,0,1]],down:[[0,0,0],[1,0,0],[1,0,1],[0,0,1]],up:[[0,1,0],[0,1,1],[1,1,1],[1,1,0]],north:[[0,0,0],[0,1,0],[1,1,0],[1,0,0]],south:[[0,0,1],[1,0,1],[1,1,1],[0,1,1]]};
      const dims={west:[2,1],east:[2,1],down:[0,2],up:[0,2],north:[0,1],south:[0,1]};
      const elements=this._motion||this.model.elements||[];
      const sides={up:0,down:1,north:2,south:3,east:4,west:5};
      const limits=[this.limit.x/2,this.limit.y/2,this.limit.z/2],section=limits.some(v=>v<16);
      // Composite once per material, not once per voxel: skin, broth, oil film, glass.
      const layer=el=>el.opticalLayer||(el.transmission?1:0);
      let passes=1;
      for(const el of elements)passes|=1<<layer(el);
      const layered=passes!==1;
      if(layered&&this.back?.length!==out.length)this.back=new Uint8ClampedArray(out.length);
      for(let pass=0;passes;pass++,passes>>=1){
      if(!(passes&1))continue;
      if(pass)this.back.set(out);
      for(let ei=0;ei<elements.length;ei++){const el=elements[ei];if(!el.from||!el.to||layer(el)!==pass)continue;
        if(!layered&&!section&&el.visibleMask===0)continue;
        const lo=el.from,hi=section?el.to.map((v,k)=>Math.min(v,limits[k])):el.to;
        if(hi.some((v,k)=>v<=lo[k]))continue;
        for(const key of keys){const face=el.color||el.faces?.[key];if(!face)continue;const axis=key==='west'||key==='east'?0:key==='down'||key==='up'?1:2,edge=key==='west'||key==='down'||key==='north'?lo[axis]:hi[axis];
          const side=sides[key],exposed=limits[axis]<16&&edge===limits[axis]&&(hi[axis]<el.to[axis]||!(el.visibleMask&(1<<side)));
          if(!layered&&!exposed&&el.visibleMask!=null&&!(el.visibleMask&(1<<side)))continue;
          const [uAxis,vAxis]=dims[key],tile=exposed?el.interior?.[side]:null;
          let uv=face.uv||[0,0,16,16];
          if(tile!=null){
            // Use the same plate coordinates as exported cuts, continuous across adjacent cuboids.
            const u=tile%8*2+lo[uAxis]/8,v=Math.floor(tile%64/8)*2;
            uv=[u,v+lo[vAxis]/8,0,v+2-lo[vAxis]/8];
          }
          const tex=!el.color&&this._tex(tile==null?face.texture??0:Math.floor(tile/64),el.images),src=tex&&tex._pixels,tw=src&&src.width,th=src&&src.height;
          const corners=layouts[key].map(q=>{const p=[0,0,0];p[axis]=edge;p[uAxis]=q[uAxis]?hi[uAxis]:lo[uAxis];p[vAxis]=q[vAxis]?hi[vAxis]:lo[vAxis];return p;});
          // Blockbench cube UVs follow face orientation; ranges are in 1/16-image units.
          const uvpts=corners.map(p=>[uv[0]+(p[uAxis]-lo[uAxis])*2/16,key==='up'?uv[1]+(p[vAxis]-lo[vAxis])*2/16:uv[3]-(p[vAxis]-lo[vAxis])*2/16]);
          const shade=key==='up'?1:(axis===2?.84:.70);
          const pts=corners.map(p=>this._project(p,cx,cy,s));
          for(const tri of [[0,1,2],[0,2,3]]){
            const a=pts[tri[0]],b=pts[tri[1]],d=pts[tri[2]],area=(b[0]-a[0])*(d[1]-a[1])-(b[1]-a[1])*(d[0]-a[0]);if(Math.abs(area)<1e-8)continue;
            const xmin=Math.max(0,Math.floor(Math.min(a[0],b[0],d[0]))),xmax=Math.min(W-1,Math.ceil(Math.max(a[0],b[0],d[0]))),ymin=Math.max(0,Math.floor(Math.min(a[1],b[1],d[1]))),ymax=Math.min(H-1,Math.ceil(Math.max(a[1],b[1],d[1])));
            for(let py=ymin;py<=ymax;py++)for(let px=xmin;px<=xmax;px++){const xx=px+.5,yy=py+.5,w0=((b[0]-xx)*(d[1]-yy)-(b[1]-yy)*(d[0]-xx))/area,w1=((d[0]-xx)*(a[1]-yy)-(d[1]-yy)*(a[0]-xx))/area,w2=1-w0-w1;if(w0<0||w1<0||w2<0)continue;
              const z=w0*a[2]+w1*b[2]+w2*d[2],idx=py*W+px;if(z<=depth[idx])continue;depth[idx]=z;
              if(!this._motion&&this.onPick){
                const A=corners[tri[0]],B=corners[tri[1]],D=corners[tri[2]];
                const gx=Math.min(Math.ceil(hi[0]*2)-1,Math.max(lo[0]*2,Math.floor(2*(w0*A[0]+w1*B[0]+w2*D[0]))));
                const gz=Math.min(Math.ceil(hi[2]*2)-1,Math.max(lo[2]*2,Math.floor(2*(w0*A[2]+w1*B[2]+w2*D[2]))));
                this.pixels[idx]=((ei+1)<<10)|(gz<<5)|gx;
              }
              if(el.color){const i=idx*4;out[i]=el.color[0]*shade;out[i+1]=el.color[1]*shade;out[i+2]=el.color[2]*shade;out[i+3]=255;continue;}
              if(!src)continue;
              const uu=(w0*uvpts[tri[0]][0]+w1*uvpts[tri[1]][0]+w2*uvpts[tri[2]][0])*16;
              const vv=(w0*uvpts[tri[0]][1]+w1*uvpts[tri[1]][1]+w2*uvpts[tri[2]][1])*16;
              const si=(Math.min(th-1,Math.floor(vv))*tw+Math.min(tw-1,Math.floor(uu)))*4,oi=idx*4;
              out[oi]=src.data[si]*shade;out[oi+1]=src.data[si+1]*shade;out[oi+2]=src.data[si+2]*shade;out[oi+3]=src.data[si+3];
              if(pass&&this.back[oi+3]){
                const opacity=1-(el.transmission??(1-out[oi+3]/255));
                const behind=(1-opacity)*this.back[oi+3]/255,alpha=opacity+behind;
                for(let j=oi;j<oi+3;j++)out[j]+=(this.back[j]-out[j])*behind/alpha;
                out[oi+3]=255*alpha;
              }
            }
          }
        }
      }
      }
      ctx.putImageData(image,0,0);
    }
    pick(clientX,clientY){const r=this.canvas.getBoundingClientRect(),dpr=window.devicePixelRatio||1,x=Math.floor((clientX-r.left)*dpr),y=Math.floor((clientY-r.top)*dpr),w=this.canvas.width;if(x<0||y<0||x>=w||y>=this.canvas.height)return null;const v=this.pixels[y*w+x];return v?{x:v&31,z:(v>>5)&31,token:this.blocks[(v>>>10)-1]}:null;}
  }
  window.PlateView=PlateView;
})();
