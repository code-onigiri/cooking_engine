const vm=require('node:vm'),fs=require('node:fs');
class Node {
  children=[]; selectedOptions=[{textContent:'metric'}];
  append(x){this.children.push(x)}
  add(x){this.append(x)}
  setAttribute(k,v){this[k]=v}
}
const nodes={metric:Object.assign(new Node(),{value:2})};
const document={getElementById:id=>nodes[id]??=new Node(),createElement:()=>new Node()};
const code=fs.readFileSync('compare40.html','utf8').split('<script>')[1].split('</script>')[0];
vm.runInNewContext(code+`
for(let i=0;i<38;i++){
 show(i);
 if(!r.script || !r.trace.length || !r.passed)throw Error(r.name);
 for(let k=1;k<=4;k++){
   $('metric').value=k;
   for(const t of [0,r.trace.length-1]){
     $('cursor').value=t;plot();
     if(/NaN|undefined/.test($('read').textContent+$('plot').innerHTML))throw Error(r.name);
   }
 }
}
`,{document,Option:Node});
console.log('38 dishes × 4 series × 2 endpoints OK');
