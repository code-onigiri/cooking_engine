const fs=require('node:fs'),vm=require('node:vm'),assert=require('node:assert/strict')
const fields={mode:{value:'still'},power:{value:'1600'},summary:{},cards:{}}
const page=fs.readFileSync('compare405.html','utf8')
vm.runInNewContext(page.split('<script>')[1].split('</script>')[0],{document:{getElementById:id=>fields[id]}})
for(const power of ['1600','2600'])for(const mode of ['still','stir','toss','both','pile']){
    fields.mode.value=mode
    fields.power.value=power
    fields.mode.onchange()
    assert.equal(fields.cards.innerHTML.match(/<article>/g).length,3)
    assert.doesNotMatch(fields.summary.textContent+fields.cards.innerHTML,/NaN|undefined/)
}
assert.equal(page.match(/<tr>/g).length,44)
console.log('10 controls and 38 dish rows OK')
