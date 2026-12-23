const html=require('fs').readFileSync('compare411.html','utf8');
const elements={};
const document={getElementById:id=>elements[id]??={value:0}};
eval(html.split('<script>')[1].split('</script>')[0]+`
let count=0;
for(let i=0;i<cases.length;i++){
 d.value=i;change();
 for(let j=0;j<stocks.length;j++){a.value=j;show();if(/NaN|Infinity/.test(el('bar').innerHTML+el('ledger').innerHTML))throw Error(i)}
 for(let j=1;j<=b.max;j++){b.value=j;show();if(!el('mouth').innerHTML)throw Error(j);count++}
}
console.log(cases.length,count)`);
