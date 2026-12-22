const fs=require('fs'), vm=require('vm'), assert=require('assert')
const dom={dish:{value:'小籠包'},bite:{value:1}}
const document={getElementById:id=>dom[id]??={}}
vm.runInNewContext(fs.readFileSync(__dirname+'/compare408.html','utf8').split('<script>')[1].split('</script>')[0],{document})
let n=0
for(const value of ['餃子','小籠包','カツ丼']){
 dom.dish.value=value
 dom.dish.onchange()
 for(const name of dom.variant.innerHTML.split('<option>').slice(1)){
  dom.variant.value=name.split('<')[0]
  dom.variant.onchange()
  for(let i=1;i<=Number(dom.bite.max);i++){
   dom.bite.value=i
   dom.bite.oninput()
   assert(!/NaN|undefined|Infinity/.test(dom.bars.innerHTML))
   assert(dom.ledger.textContent.endsWith('収支差 0 mg'))
   n++
  }
 }
}
assert.equal(n,617)
console.log(n,'bite views')
