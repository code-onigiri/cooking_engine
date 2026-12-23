const elements={};
const document={getElementById:id=>elements[id]??={value:id==='b'?1:0}};
const html=require('fs').readFileSync('compare412.html','utf8');
eval(html.split('<script>')[1].split('</script>')[0]+`
let total=0;
for(let i=0;i<Object.keys(data).length;i++){
 d.value=i;d.onchange();
 for(let j=1;j<=b.max;j++){
  b.value=j;
  for(let h=0;h<labels.length;h++){
   m.value=h;draw();
   if(/NaN|undefined|Infinity/.test(el('table').innerHTML+el('plot').innerHTML))throw Error(i);
  }
  total+=Object.keys(Object.values(data)[i]).length;
 }
}
console.log(total)`);
