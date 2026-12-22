const fs=require('node:fs'),vm=require('node:vm'),assert=require('node:assert/strict')
const html=fs.readFileSync('compare407.html','utf8')
const fields={}
class Node {
    options=[]
    add(o){if(!this.options.length)this.value=o.value;this.options.push(o)}
}
const ctx={document:{getElementById:id=>fields[id]??=new Node},Option:class{constructor(label,value){this.value=value}}}
vm.runInNewContext(html.split('<script>')[1].split('</script>')[0],ctx)
let n=0
for(const dish of fields.dish.options)for(const mode of fields.mode.options){
    fields.dish.value=dish.value;fields.mode.value=mode.value;fields.mode.onchange()
    const count=(fields.parts.innerHTML.match(/<tr>/g)||[]).length
    assert.equal((fields.pile.innerHTML.match(/class="cell"/g)||[]).length,count)
    assert.doesNotMatch(JSON.stringify(fields),/undefined|NaN/)
    if(mode.value==='strong'||mode.value==='long_stir')
        assert.equal((fields.pile.innerHTML.match(/<article>/g)||[]).length,count)
    if(mode.value==='base'||mode.value==='restack')
        assert.equal((fields.pile.innerHTML.match(/<article>/g)||[]).length,1)
    n++
}
assert.equal(n,27);console.log(n+' scenarios OK')
