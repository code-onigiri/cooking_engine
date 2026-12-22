// Exercise the standalone renderer and selector callbacks without a browser.
const fs = require('node:fs'), vm = require('node:vm');
const source = fs.readFileSync('compare34.html','utf8').split('<script>')[1].split('</script>')[0];
class Element {
  children = {};
  querySelector(id){return this.children[id] ??= new Element()}
  replaceChildren(...items){this.items=items}
  append(...items){this.items=items}
}
const root=new Element();
const document={getElementById:id=>root.querySelector(id),createElement:()=>new Element(),querySelectorAll:()=>[]};
vm.runInNewContext(source+`
for(let i=0;i<3;i++){
 show(i);
 console.log($('info').textContent);
 const boxes=$('results').items;
 if(boxes.length!==2 || !boxes[1].items[1].innerHTML.includes('投影面積')) throw Error('shape');
 for(const block of boxes){
  const box=block.items[1];
  box.querySelector('select').onchange({target:{selectedIndex:0}});
  box.querySelector('.metric').onchange();
 }
}`,{document,console},{filename:'compare34.html'});
