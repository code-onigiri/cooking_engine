// Test the standalone viewer without browser dependencies.
const fs = require('node:fs'), vm = require('node:vm');
const source = fs.readFileSync('compare26.html','utf8').split('<script>')[1].split('</script>')[0];
const nodes = {};
const document = {getElementById(id){return nodes[id] ??= {value:1}}};
vm.runInNewContext(source + `
for (const a in data) for (const b in data) {
  $('a').value=a; $('b').value=b; select();
  for (const at of [0,1,25, end]) {
    time.value=at; draw();
    if(! $('plots').innerHTML.includes('<svg') || /NaN|undefined|Infinity/.test($('plots').innerHTML))
      throw Error(a+' '+b);
  }
}
`,{document,clearInterval});
console.log('Viewer smoke test passed');
