(function(){
  if(!document.body){return;}
  function ensureCss(){
    if(document.getElementById('erhema-page-fix')){return;}
    var style=document.createElement('style');
    style.id='erhema-page-fix';
    style.textContent=
      'html{padding-top:0!important;scroll-padding-top:72px!important}'+
      'header.appbar{top:0!important;background:var(--paper)!important;'+
      'backdrop-filter:none!important;-webkit-backdrop-filter:none!important}'+
      'a[href^="http://tjc.org"],a[href^="https://tjc.org"],'+
      'a[href*="//tjc.org"],'+
      'a[href*=".tjc.org"]:not([href*="bible.tjc.org"]),'+
      'a[href*="truejesus"]{display:none!important}';
    (document.head||document.documentElement).appendChild(style);
  }
  function fixBar(){
    ensureCss();
    var bar=document.querySelector('header.appbar');
    if(bar){
      bar.style.setProperty('top','0','important');
      bar.style.setProperty('background','var(--paper)','important');
      bar.style.setProperty('backdrop-filter','none','important');
      bar.style.setProperty('-webkit-backdrop-filter','none','important');
    }
  }
  var brandPatterns=[
    '真耶稣教会国际联合总会（International Assembly of the True Jesus Church）',
    '（International Assembly of the True Jesus Church）',
    '(International Assembly of the True Jesus Church)',
    '真耶稣教会国际联合总会',
    'International Assembly of the True Jesus Church',
    'True Jesus Church',
    '真耶稣教会'
  ];
  function stripBrand(s){
    for(var i=0;i<brandPatterns.length;i++){
      s=s.split(brandPatterns[i]).join('');
    }
    return s;
  }
  function hasBrand(s){
    for(var i=0;i<brandPatterns.length;i++){
      if(s.indexOf(brandPatterns[i])>=0){return true;}
    }
    return false;
  }
  function onlyBrand(s){
    if(!hasBrand(s)){return false;}
    return stripBrand(s).replace(/[\s:：·|,，。.\-—]/g,'')==='';
  }
  function hideBrand(){
    if(window.__erhemaHiding){return;}
    window.__erhemaHiding=true;
    try{
      var links=document.querySelectorAll('a[href]');
      for(var i=0;i<links.length;i++){
        var a=links[i];
        var text=(a.textContent||'').trim();
        var href=a.getAttribute('href')||'';
        var hide=false;
        if(href){
          try{
            var u=new URL(href,location.href);
            var h=u.hostname.toLowerCase();
            if(h!=='bible.tjc.org'&&h!=='www.bible.tjc.org'&&
              (h==='tjc.org'||h.indexOf('tjc.org')===0||h.indexOf('.tjc.org')>=0||h.indexOf('truejesus')>=0)){
              hide=true;
            }
          }catch(e){}
        }
        if(!hide&&onlyBrand(text)){hide=true;}
        if(hide){a.style.setProperty('display','none','important');}
      }
      var walker=document.createTreeWalker(document.body,NodeFilter.SHOW_TEXT,null);
      var nodes=[];
      while(walker.nextNode()){
        var node=walker.currentNode;
        if(node.nodeValue&&hasBrand(node.nodeValue)){
          var parent=node.parentElement;
          if(parent&&!/^(SCRIPT|STYLE|NOSCRIPT|TEXTAREA)$/.test(parent.tagName)){nodes.push(node);}
        }
      }
      for(var j=0;j<nodes.length;j++){
        var n=nodes[j],p=n.parentElement;
        if(!p){continue;}
        var t=(p.textContent||'').trim();
        if(onlyBrand(t)){
          p.style.setProperty('display','none','important');
        }else{
          var cleaned=stripBrand(n.nodeValue);
          if(cleaned!==n.nodeValue){n.nodeValue=cleaned;}
          if(!p.textContent.trim()&&!p.children.length){p.style.setProperty('display','none','important');}
        }
      }
    }catch(e){}
    setTimeout(function(){window.__erhemaHiding=false;},0);
  }
  var html=document.documentElement;
  html.style.setProperty('padding-top','0','important');
  html.style.setProperty('scroll-padding-top','72px','important');
  fixBar();
  hideBrand();
  function setupScroll(){
    if(window.__erhemaScrollWatch){return;}
    window.__erhemaScrollWatch=true;
    var shown=false,raf=0;
    function scrollEl(t){
      if(!t||t===document||t===document.documentElement||t===document.body){
        return document.scrollingElement||document.documentElement;
      }
      return t;
    }
    function report(el){
      var top=Math.max(el?el.scrollTop:0,window.pageYOffset||0);
      var can=shown?top>280:top>400;
      if(can!==shown){
        shown=can;
        try{if(window.ErhemaScroll){window.ErhemaScroll.setScrollState(can);}}catch(e){}
      }
    }
    document.addEventListener('scroll',function(e){
      var el=scrollEl(e.target);
      window.__erhemaScrollEl=el;
      if(raf){return;}
      raf=requestAnimationFrame(function(){raf=0;report(el);});
    },true);
    window.__erhemaScrollTop=function(){
      var el=window.__erhemaScrollEl;
      var start=Math.max(window.pageYOffset||0,el&&el.isConnected!==false?el.scrollTop||0:0);
      try{
        if(el&&el.isConnected!==false&&el!==document.documentElement&&el!==document.body&&el!==document.scrollingElement){
          el.scrollTo({top:0,behavior:'smooth'});
        }
        window.scrollTo({top:0,behavior:'smooth'});
      }catch(e){
        if(el){el.scrollTop=0;}
        window.scrollTo(0,0);
        return;
      }
      if(start>0){
        setTimeout(function(){
          var now=Math.max(window.pageYOffset||0,el&&el.isConnected!==false?el.scrollTop||0:0);
          if(now>=start-1){
            if(el){el.scrollTop=0;}
            window.scrollTo(0,0);
          }
        },800);
      }
    };
    report(document.scrollingElement||document.documentElement);
  }
  setupScroll();
  function setupConvert(){
    if(window.__erhemaT2S===false||window.__erhemaConvertWatch){return;}
    var data=window.__erhemaT2SMap;
    if(!data||!data[0]||data[0].length!==data[1].length){return;}
    window.__erhemaConvertWatch=true;
    var MAP={};
    for(var i=0;i<data[0].length;i++){MAP[data[0].charAt(i)]=data[1].charAt(i);}
    var PRE=[
      ['坐著','坐着'],['站著','站着'],['看著','看着'],['拿著','拿着'],
      ['說著','说着'],['笑著','笑着'],['睡著','睡着'],['活著','活着'],
      ['接著','接着'],['隨著','随着'],['走著','走着'],['穿著','穿着'],
      ['帶著','带着'],['開著','开着'],['關著','关着'],['記著','记着'],
      ['聽著','听着'],['想著','想着'],['等著','等着'],['留著','留着'],
      ['為著','为着'],['因著','因着'],['靠著','靠着'],['憑著','凭着'],
      ['本著','本着'],['向著','向着'],['望著','望着'],['藉著','借着'],
      ['沉著','沉着'],['著手','着手'],['著眼','着眼'],['著重','着重'],
      ['著想','着想'],['著急','着急'],['著迷','着迷'],['著實','着实'],
      ['著落','着落'],['著陸','着陆'],['著墨','着墨'],
      ['藉口','借口'],['藉故','借故'],['藉由','借由'],['藉此','借此'],
      ['藉助','借助'],['藉機','借机'],['憑藉','凭借'],
      ['藉基督','借基督'],['藉耶穌','借耶穌'],['藉聖靈','借聖靈'],
      ['瞭解','了解'],['明瞭','明了'],['一目瞭然','一目了然'],
      ['項鍊','项链'],['鎖鍊','锁链'],['鐵鍊','铁链'],['鍊子','链子'],
      ['鍊條','链条'],['手鍊','手链'],['拉鍊','拉链'],['金鍊','金链'],
      ['銀鍊','银链'],['鉸鍊','铰链'],
      ['傢俱','家具'],['傢俬','家私'],['瀋陽','沈阳']
    ];
    var POST=[
      ['干坤','乾坤'],['干隆','乾隆'],['干卦','乾卦']
    ];
    function convertPart(s){
      for(var i=0;i<PRE.length;i++){if(s.indexOf(PRE[i][0])>=0){s=s.split(PRE[i][0]).join(PRE[i][1]);}}
      s=s.replace(/[\u3400-\u9FFF]/g,function(ch){return MAP[ch]||ch;});
      for(var j=0;j<POST.length;j++){if(s.indexOf(POST[j][0])>=0){s=s.split(POST[j][0]).join(POST[j][1]);}}
      return s;
    }
    var URL_RE=/((?:https?:\/\/|mailto:|tel:|www\.)[^\s<>"'，。；、）】]+)/gi;
    function convertText(s){
      if(!s){return s;}
      var parts=s.split(URL_RE);
      for(var i=0;i<parts.length;i+=2){parts[i]=convertPart(parts[i]);}
      return parts.join('');
    }
    function skipText(node){
      var p=node.parentElement;
      if(!p){return true;}
      if(p.isContentEditable){return true;}
      if(p.closest){
        if(p.closest('script,style,noscript,textarea,input,select,option,code,pre,kbd,samp,[contenteditable]:not([contenteditable="false"]),[translate="no"]')){return true;}
      }else if(/^(SCRIPT|STYLE|NOSCRIPT|TEXTAREA|INPUT|SELECT|OPTION|CODE|PRE|KBD|SAMP)$/.test(p.tagName)){
        return true;
      }
      return false;
    }
    var done=new WeakMap();
    function convertNode(node){
      if(!node||node.nodeType!==3||skipText(node)){return;}
      var cur=node.nodeValue;
      if(done.get(node)===cur){return;}
      var next=convertText(cur);
      if(next!==cur){done.set(node,next);node.nodeValue=next;}
      else{done.set(node,cur);}
    }
    var schedule=window.requestIdleCallback?function(fn){requestIdleCallback(fn,{timeout:800});}:function(fn){setTimeout(fn,16);};
    function walk(w){
      var n=0;
      while(n<250){
        var node=w.nextNode();
        if(!node){return;}
        convertNode(node);n++;
      }
      schedule(function(){walk(w);});
    }
    walk(document.createTreeWalker(document.body,NodeFilter.SHOW_TEXT,null));
    var pending=[],timer=0;
    function flush(){
      timer=0;
      var list=pending;pending=[];
      for(var i=0;i<list.length;i++){
        var item=list[i];
        if(item.nodeType===3){convertNode(item);}
        else if(item.nodeType===1&&item.isConnected!==false){walk(document.createTreeWalker(item,NodeFilter.SHOW_TEXT,null));}
      }
    }
    new MutationObserver(function(records){
      for(var i=0;i<records.length;i++){
        var r=records[i];
        if(r.type==='characterData'){pending.push(r.target);}
        else{for(var j=0;j<r.addedNodes.length;j++){pending.push(r.addedNodes[j]);}}
      }
      if(pending.length&&!timer){timer=setTimeout(flush,250);}
    }).observe(document.body,{childList:true,subtree:true,characterData:true});
  }
  setupConvert();
  function send(){
    try{
      var bg=getComputedStyle(document.body).backgroundColor;
      var m=bg.match(/rgba?\((\d+),\s*(\d+),\s*(\d+)/);
      var dark;
      if(m){dark=(0.299*+m[1]+0.587*+m[2]+0.114*+m[3])/255<0.5;}
      else{dark=matchMedia('(prefers-color-scheme: dark)').matches;}
      var hex='';
      if(m){hex='#'+[m[1],m[2],m[3]].map(function(x){return ('0'+parseInt(x,10).toString(16)).slice(-2);}).join('');}
      if(window.ErhemaTheme){window.ErhemaTheme.setTheme(dark,hex);}
    }catch(e){}
  }
  send();
  if(!window.__erhemaThemeObserver){
    window.__erhemaThemeObserver=true;
    new MutationObserver(function(){fixBar();send();}).observe(document.documentElement,{attributes:true,attributeFilter:['data-reader-theme','class','style']});
    new MutationObserver(function(){fixBar();send();}).observe(document.body,{attributes:true,attributeFilter:['class','style']});
  }
  if(!window.__erhemaBrandObserver){
    window.__erhemaBrandObserver=true;
    var brandTimer=null;
    new MutationObserver(function(){
      if(window.__erhemaHiding||brandTimer){return;}
      brandTimer=setTimeout(function(){brandTimer=null;hideBrand();},350);
    }).observe(document.body,{childList:true,subtree:true,characterData:true});
  }
})();
