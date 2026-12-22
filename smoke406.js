const fs=require('node:fs'),vm=require('node:vm'),assert=require('node:assert/strict')
const page=fs.readFileSync('compare406.html','utf8')
const items=[],fields={dish:{add:o=>items.push(o)},cards:{},comment:{}}
vm.runInNewContext(page.split('<script>')[1].split('</script>')[0],{document:{getElementById:id=>fields[id]},Option:class {}})
assert.equal(items.length,38)
for(let i=0;i<38;i++){
 fields.dish.value=i
 fields.dish.onchange()
 assert.equal(fields.cards.innerHTML.match(/<article>/g).length,6)
 assert.doesNotMatch(fields.cards.innerHTML+fields.comment.textContent,/NaN|undefined/)
}
console.log('38 selectors × 6 fluxes OK')
