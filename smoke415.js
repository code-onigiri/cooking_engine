const html=require('fs').readFileSync('compare415.html','utf8');
const nodes={};
const document={getElementById:k=>nodes[k]??={value:k==='i'?1:0},querySelectorAll:()=>[]};
eval(html.split('<script>')[1].split('</script>')[0]+`
for(let j=0;j<16;j++){
 d.value=j;draw();
 for(let k=1;k<=8;k++){
  i.value=k;bite();
  if(/NaN|undefined|Infinity/.test(['bite','heat','summary','ledger','ref'].map(q=>$(q).innerHTML).join('')))throw Error(j+' '+k)
 }
 if(cases[j].bites.reduce((a,b)=>a+Number(b.food),0)!=cases[j].food)throw Error(j);
}
console.log('16 cases, 128 bites');
`);
