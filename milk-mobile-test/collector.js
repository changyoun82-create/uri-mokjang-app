(function(){
"use strict";
function validate(records,year,month,half,today){
 if(!Number.isInteger(year)||month<1||month>12||!["상","하"].includes(half))throw Error("조회 기간 오류");
 const out=new Map(),max=new Date(Date.UTC(year,month,0)).getUTCDate();
 for(const r of records){
  const m=/^(\d{2})\/(\d{2})$/.exec(r.date), a=String(r.amount).trim();
  if(!m||+m[1]!==month||+m[2]<1||+m[2]>max||(+m[2]<=15)!==(half==="상"))throw Error("조회 기간과 다른 표입니다");
  const date=year+"-"+m[1]+"-"+m[2];
  if(date>today)throw Error("미래 기록은 저장하지 않습니다");
  if(!/^(?:\d+|\d{1,3}(?:,\d{3})+)(?:\.\d{1,3})?$/.test(a))throw Error("납유량 형식 오류");
  const amount=Number(a.replace(/,/g,""));if(!Number.isFinite(amount)||amount<=0||amount>1000000)throw Error("납유량 범위 오류");
  if(out.has(date)&&out.get(date)!==amount)throw Error("같은 날짜의 수치가 서로 다릅니다");
  out.set(date,amount);
 }
 return Array.from(out,([date,amount])=>({date,amount})).sort((a,b)=>a.date.localeCompare(b.date));
}
function merge(old,rows){
 const entries={...old};let added=0,duplicate=0,conflict=0;
 for(const r of rows){if(Object.prototype.hasOwnProperty.call(entries,r.date)){if(entries[r.date]===r.amount)duplicate++;else conflict++;}else{entries[r.date]=r.amount;added++;}}
 return {entries,added,duplicate,conflict};
}
function localToday(){let parts=new Intl.DateTimeFormat('en-CA',{timeZone:'Asia/Seoul',year:'numeric',month:'2-digit',day:'2-digit'}).formatToParts(new Date());return ['year','month','day'].map(k=>parts.find(p=>p.type===k).value).join('-');}
function actor(){const t=document.querySelector('#hdrUser .topNavi span');const mobile=document.querySelector('#hdrUser .InfoBox02-01 p');const b=Array.from(document.querySelectorAll('#hdrUser button')).some(e=>e.innerText.trim()==='로그아웃');return b?(t?.innerText?.trim()||mobile?.innerText?.trim()||''):'';}
function selectors(){return ['SCH_YEAR1','SCH_MONTH','SCH_HALF'].map(n=>document.querySelector('#tab02 select[name="'+n+'"]'));}
function visible(e){return !!e&&e.getBoundingClientRect().width>0&&e.getBoundingClientRect().height>0;}
function step(command){
 const account=actor();
 if(!account)return {status:'login'};
 if(location.pathname!='/user/Fi/Fi010L.do')return {status:'navigate',account};
 const tab=document.querySelector('#tab02');
 if(!visible(tab)){const a=document.querySelector('a[href="#tab02"]');if(a)a.click();return {status:'wait',account};}
 if(command==='identify')return {status:'ready',account};
 const today=localToday(),[y,m,d]=today.split('-').map(Number),h=d<=15?'상':'하', key=today.slice(0,7)+h;
 const [ys,ms,hs]=selectors();
 const root=tab.querySelector('.datePartBox');
 if(!ys||!ms||!hs||!root)return {status:'error',message:'조회 양식이 변경됐습니다.',account};
 if(command==='start'){
  const query={root,key,changed:false,account,started:Date.now()};
  window.__milkProbe?.observer?.disconnect();
  query.observer=new MutationObserver(records=>{query.changed ||= records.some(r=>{const t=r.target.nodeType===1?r.target:r.target.parentElement;return !!t?.closest(".datePartBox")||[...r.addedNodes,...r.removedNodes].some(n=>n.nodeType===1&&(n.matches(".datePartBox")||n.querySelector(".datePartBox")));});});
  query.observer.observe(tab,{childList:true,characterData:true,subtree:true});
  window.__milkProbe=query;
  ys.value=String(y);ms.value=String(m);hs.value=h;
  if(ys.value!==String(y)||ms.value!==String(m)||hs.value!==h)return {status:'error',message:'조회 기간을 설정할 수 없습니다.',account};
  const button=Array.from(tab.querySelectorAll('button.search')).find(visible);
  if(!button)return {status:'error',message:'검색 버튼을 찾지 못했습니다.',account};
  query.changed=false;button.click();
  return {status:'wait',account};
 }
 const q=window.__milkProbe;
 if(!q||q.account!==account||q.key!==key||ys.value!==String(y)||ms.value!==String(m)||hs.value!==h)return {status:'restart',account};
 if(!q.changed||Date.now()-q.started<2500)return {status:'wait',account};
 const rows=Array.from(tab.querySelectorAll('.datePartBox dl')).filter(visible).map(el=>({date:el.querySelector('dt')?.innerText?.trim()||'',amount:el.querySelector('dd')?.innerText?.trim()||''})).filter(r=>/^\d{2}\/\d{2}$/.test(r.date)&&r.amount&&!/^[-–—]$/.test(r.amount));
 if(!rows.length)return {status:'wait',account};
 try{
  const parsed=validate(rows,y,m,h,today);
  const sig=JSON.stringify(parsed);
  if(q.sig!==sig){q.sig=sig;return {status:'wait',account};}
  q.observer.disconnect();return {status:'done',account,rows:parsed};
 }catch(e){return {status:'wait',account};}
}
const api={validate,merge,step};
if(typeof module!=='undefined')module.exports=api;
else window.__milkCollector=api;
})();
