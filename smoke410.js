const fs=require('fs'),vm=require('vm'),assert=require('assert')
const dom={dish:{value:'小籠包'}}
const document={getElementById:id=>dom[id]??={setAttribute(){}}}
vm.runInNewContext(fs.readFileSync(__dirname+'/compare410.html','utf8').split('<script>')[1].split('</script>')[0],{document})
const options=e=>[...e.innerHTML.matchAll(/<option>([^<]+)/g)].map(x=>x[1])
let n=0
for(const dish of options(dom.dish)){
 dom.dish.value=dish
 dom.dish.onchange()
 for(const v of options(dom.cond)){
  dom.cond.value=v
  dom.cond.onchange()
  assert(!/undefined|NaN/.test(dom.legend.innerHTML+dom.metric.innerHTML+dom.foods.innerHTML))
  n++
 }
}
assert.equal(n,26)
for(const id of ['small','large']){
 dom[id].onclick()
 assert.equal(dom.bench.innerHTML.split('器具').length,7)
}
console.log(n,'conditions, 12 benchmarks OK')
