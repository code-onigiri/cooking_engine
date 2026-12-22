const fs=require('fs'),vm=require('vm'),assert=require('assert')
const dom={heat:{value:5},case:{value:0},time:{value:4}}
const document={getElementById:id=>dom[id]??={style:{}}}
vm.runInNewContext(fs.readFileSync(__dirname+'/compare409.html','utf8').split('<script>')[1].split('</script>')[0],{document})
assert(dom.stats.innerHTML.includes('1.593 g'))
for(let j=0;j<12;j++){dom.heat.value=j;dom.heat.oninput();assert(!dom.cook.innerHTML.includes('NaN'))}
for(let j=0;j<18;j++){
 dom.case.value=j
 dom.case.onchange()
 for(const i of [0,1,dom.time.max]){
  dom.time.value=i
  dom.time.oninput()
  assert(!/NaN|undefined/.test(dom.stats.innerHTML+dom.chart.innerHTML+dom.detail.textContent))
 }
}
console.log('12 heating points and 18 first-bite curves OK')
