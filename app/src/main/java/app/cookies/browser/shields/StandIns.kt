package app.cookies.browser.shields

/**
 * Harmless stand-ins for the ad scripts sites check for. A page that finds the script "loaded", with
 * the objects and answers it expects, carries on; nothing is fetched from any ad network and no ad
 * is shown. Cookies' own code, written from the scripts' public interfaces; the same idea as uBlock
 * Origin's redirect resources, whose names its lists use (see [Stealth]).
 */
internal object StandIns {
    const val NOOP = "(function(){})();"

    /** Google AdSense: slots pushed into `adsbygoogle` are taken over and look filled. */
    const val ADSBYGOOGLE = """(function(){
var w=window,n=0;
function fill(el){ if(!el||el.getAttribute('data-adsbygoogle-status'))return; el.setAttribute('data-adsbygoogle-status','done'); el.setAttribute('data-ad-status','filled');
  try{ var f=document.createElement('iframe'); f.id='aswift_'+(n++); f.style.cssText='height:1px;width:1px;border:0;visibility:hidden'; el.appendChild(f); }catch(e){} }
function all(){ var l=document.querySelectorAll('ins.adsbygoogle'); for(var i=0;i<l.length;i++)fill(l[i]); }
var p={loaded:true,length:0,push:function(){ all(); return 1; }};
try{ Object.defineProperty(w,'adsbygoogle',{get:function(){return p},set:function(){},configurable:true}); }catch(e){ w.adsbygoogle=p; }
w.google_ad_status=1; all(); document.addEventListener('DOMContentLoaded',all);
})();"""

    /** Google Publisher Tag (googletag): commands are run so the page carries on as if ads loaded. */
    const val GPT = """(function(){
var noop=function(){},self=function(){return this};
var slot={addService:self,defineSizeMapping:self,setTargeting:self,setCollapseEmptyDiv:self,clearTargeting:self,
getSlotElementId:function(){return ''},getAdUnitPath:function(){return ''},getTargeting:function(){return []},getTargetingKeys:function(){return []},setConfig:self,set:self,get:function(){return null}};
var pubads={addEventListener:self,removeEventListener:self,enableSingleRequest:self,enableLazyLoad:self,collapseEmptyDivs:self,
disableInitialLoad:self,enableAsyncRendering:self,setTargeting:self,clearTargeting:self,refresh:noop,clear:noop,display:noop,
getSlots:function(){return []},setPrivacySettings:self,setRequestNonPersonalizedAds:self,setCentering:self,set:self,get:function(){return null},
updateCorrelator:self,setLocation:self,setPublisherProvidedId:self,getTargeting:function(){return []},getTargetingKeys:function(){return []}};
var cmd=[];cmd.push=function(){for(var i=0;i<arguments.length;i++){try{arguments[i]()}catch(e){}}return 0};
var old=window.googletag&&window.googletag.cmd;
var g={apiReady:true,pubadsReady:true,cmd:cmd,pubads:function(){return pubads},companionAds:function(){return pubads},content:function(){return pubads},
defineSlot:function(){return slot},defineOutOfPageSlot:function(){return slot},destroySlots:noop,display:noop,enableServices:noop,
disablePublisherConsole:noop,openConsole:noop,setConfig:noop,sizeMapping:function(){var b={addSize:function(){return b},build:function(){return []}};return b},
getVersion:function(){return '1'},enums:{OutOfPageFormat:{}}};
window.googletag=g;if(Array.isArray(old))for(var i=0;i<old.length;i++){try{old[i]()}catch(e){}}
})();"""

    /** Google Analytics / Tag Manager: pages wait for these and sometimes break without them. */
    const val ANALYTICS = """(function(){
var noop=function(){};
var ga=function(){var a=arguments[arguments.length-1];if(a&&typeof a.hitCallback==='function'){try{a.hitCallback()}catch(e){}}};
ga.create=function(){return {get:noop,set:noop,send:noop}};ga.getByName=function(){return null};ga.getAll=function(){return []};ga.remove=noop;ga.loaded=true;
var q=window.ga&&window.ga.q;window.ga=ga;if(window.GoogleAnalyticsObject)window[window.GoogleAnalyticsObject]=ga;
window.gtag=window.gtag||function(){};
var dl=window.dataLayer;if(Array.isArray(dl)){dl.hide&&dl.hide.end&&dl.hide.end();}
if(Array.isArray(q))for(var i=0;i<q.length;i++){var a=q[i];if(a&&a[a.length-1]&&typeof a[a.length-1].hitCallback==='function'){try{a[a.length-1].hitCallback()}catch(e){}}}
})();"""

    /**
     * Google's video-ad kit (IMA). Players hand the picture over to it before a video and wait to get
     * it back: with a bare empty script they never start, or say an ad blocker is on. This one says
     * the ad break ran and is over at once, so the video itself plays.
     */
    const val IMA = """(function(){
var w=window; w.google=w.google||{}; if(w.google.ima&&w.google.ima.VERSION)return;
function T(){ this._l={}; }
T.prototype={ addEventListener:function(t,f,o,s){ [].concat(t).forEach(function(k){ (this._l[k]=this._l[k]||[]).push({f:f,s:s}); },this); },
  removeEventListener:function(t,f){ [].concat(t).forEach(function(k){ this._l[k]=(this._l[k]||[]).filter(function(x){return x.f!==f;}); },this); },
  _e:function(e){ e.target=this; (this._l[e.type]||[]).slice().forEach(function(x){ try{ typeof x.f==='function'?x.f.call(x.s||w,e):x.f.handleEvent(e); }catch(er){} }); } };
function sub(props){ var F=function(){ T.call(this); }; F.prototype=Object.create(T.prototype); for(var k in props)F.prototype[k]=props[k]; return F; }
function noop(){} function ret(v){ return function(){return v;}; }
var E={}; ['AD_BREAK_READY','AD_BUFFERING','AD_CAN_PLAY','AD_METADATA','AD_PROGRESS','ALL_ADS_COMPLETED','CLICK','COMPLETE','CONTENT_PAUSE_REQUESTED','CONTENT_RESUME_REQUESTED','DURATION_CHANGE','EXPANDED_CHANGED','FIRST_QUARTILE','IMPRESSION','INTERACTION','LINEAR_CHANGED','LOADED','LOG','MIDPOINT','PAUSED','RESUMED','SKIPPABLE_STATE_CHANGED','SKIPPED','STARTED','THIRD_QUARTILE','USER_CLOSE','VIDEO_CLICKED','VIDEO_ICON_CLICKED','VIEWABLE_IMPRESSION','VOLUME_CHANGED','VOLUME_MUTED'].forEach(function(k){
  E[k]=({STARTED:'start',PAUSED:'pause',RESUMED:'resume',SKIPPED:'skip',VOLUME_CHANGED:'volumeChange',VOLUME_MUTED:'mute',VIEWABLE_IMPRESSION:'viewable_impression'})[k]||k.toLowerCase().replace(/_(.)/g,function(m,c){return c.toUpperCase();}); });
var pod={getAdPosition:ret(1),getIsBumper:ret(false),getMaxDuration:ret(-1),getPodIndex:ret(0),getTimeOffset:ret(0),getTotalAds:ret(1)};
var ad={getAdId:ret(''),getAdPodInfo:ret(pod),getAdSystem:ret(''),getAdvertiserName:ret(''),getApiFramework:ret(null),getCompanionAds:ret([]),getContentType:ret(''),getCreativeAdId:ret(''),getCreativeId:ret(''),getDealId:ret(''),getDescription:ret(''),getDuration:ret(0),getHeight:ret(0),getWidth:ret(0),getMediaUrl:ret(null),getMinSuggestedDuration:ret(-2),getSkipTimeOffset:ret(-1),getSurveyUrl:ret(null),getTitle:ret(''),getTraffickingParameters:ret({}),getTraffickingParametersString:ret(''),getUiElements:ret([]),getUniversalAdIdRegistry:ret('unknown'),getUniversalAdIds:ret([]),getUniversalAdIdValue:ret('unknown'),getVastMediaBitrate:ret(0),getVastMediaHeight:ret(0),getVastMediaWidth:ret(0),getWrapperAdIds:ret([]),getWrapperAdSystems:ret([]),getWrapperCreativeIds:ret([]),isLinear:ret(true),isSkippable:ret(true)};
function AdEvent(t){ this.type=t; } AdEvent.Type=E; AdEvent.prototype={getAd:ret(ad),getAdData:ret({})};
function AdError(){ this.type='adLoadError'; } AdError.Type={AD_LOAD:'adLoadError',AD_PLAY:'adPlayError'}; AdError.ErrorCode={};
AdError.prototype={getErrorCode:ret(1009),getInnerError:ret(null),getMessage:ret(''),getType:ret('adLoadError'),getVastErrorCode:ret(303),toString:ret('AdError')};
function AdErrorEvent(){ this.type='adError'; } AdErrorEvent.Type={AD_ERROR:'adError'}; AdErrorEvent.prototype={getError:function(){return new AdError();},getUserRequestContext:ret({})};
var Manager=sub({ init:noop,resize:noop,pause:noop,resume:noop,stop:noop,skip:noop,destroy:noop,expand:noop,collapse:noop,clicked:noop,focus:noop,configureAdsManager:noop,discardAdBreak:noop,updateAdsRenderingSettings:noop,
  setVolume:function(v){this._v=v;},getVolume:function(){return this._v===undefined?1:this._v;},getAdSkippableState:ret(false),getCuePoints:ret([]),getCurrentAd:ret(ad),getCurrentAdCuePoints:ret([]),getRemainingTime:ret(0),isCustomClickTrackingUsed:ret(false),isCustomPlaybackUsed:ret(false),
  start:function(){ var me=this; if(me._s)return; me._s=1; ['LOADED','CONTENT_PAUSE_REQUESTED','STARTED','FIRST_QUARTILE','MIDPOINT','THIRD_QUARTILE','COMPLETE','CONTENT_RESUME_REQUESTED','ALL_ADS_COMPLETED'].forEach(function(k){ me._e(new AdEvent(E[k])); }); } });
function LoadedEvent(m,c){ this.type='adsManagerLoaded'; this._m=m; this._c=c; } LoadedEvent.Type={ADS_MANAGER_LOADED:'adsManagerLoaded'};
LoadedEvent.prototype={getAdsManager:function(){return this._m;},getUserRequestContext:function(){return this._c||{};}};
var Settings=function(){}; Settings.prototype={getCompanionBackfill:noop,getDisableCustomPlaybackForIOS10Plus:ret(false),getFeatureFlags:ret({}),getLocale:ret(''),getNumRedirects:ret(1),getPlayerType:ret(''),getPlayerVersion:ret(''),getPpid:ret(''),isCookiesEnabled:ret(false),setAutoPlayAdBreaks:noop,setCompanionBackfill:noop,setCookiesEnabled:noop,setDisableCustomPlaybackForIOS10Plus:noop,setFeatureFlags:noop,setLocale:noop,setNumRedirects:noop,setPlayerType:noop,setPlayerVersion:noop,setPpid:noop,setSessionId:noop,setVpaidAllowed:noop,setVpaidMode:noop};
Settings.CompanionBackfillMode={ALWAYS:'always',ON_MASTER_AD:'on_master_ad'}; Settings.VpaidMode={DISABLED:0,ENABLED:1,INSECURE:2};
var settings=new Settings();
var Loader=sub({ contentComplete:noop,destroy:noop,getSettings:function(){return settings;},getVersion:ret('3.0.0'),
  requestAds:function(r,c){ var me=this; setTimeout(function(){ me._e(new LoadedEvent(new Manager(),c)); },1); } });
function Box(c){ this._c=c; try{ if(c&&c.appendChild){ var d=document.createElement('div'); d.style.cssText='display:none'; c.appendChild(d); } }catch(e){} } Box.prototype={initialize:noop,destroy:noop};
function Req(){} Req.prototype={setAdWillAutoPlay:noop,setAdWillPlayMuted:noop,setContinuousPlayback:noop};
var P=function(){};
w.google.ima={ AdDisplayContainer:Box, AdError:AdError, AdErrorEvent:AdErrorEvent, AdEvent:AdEvent, AdPodInfo:P, AdProgressData:P, AdsLoader:Loader, AdsManager:Manager, AdsManagerLoadedEvent:LoadedEvent, AdsRenderingSettings:P, AdsRequest:Req, CompanionAdSelectionSettings:P, CustomContentLoadedEvent:P, ImaSdkSettings:Settings, OmidAccessMode:{DOMAIN:'domain',FULL:'full',LIMITED:'limited'}, OmidVerificationVendor:{GOOGLE:9,OTHER:1}, UiElements:{AD_ATTRIBUTION:'adAttribution',COUNTDOWN:'countdown'}, UniversalAdIdInfo:P, VERSION:'3.0.0', ViewMode:{FULLSCREEN:'fullscreen',NORMAL:'normal'}, settings:settings };
})();"""

    /** FuckAdBlock, BlockAdBlock and SniffAdBlock: the well-known detectors, always answering "no ad blocker". */
    const val NO_DETECTOR = """(function(){
var F=function(){}, later=function(f){ if(typeof f==='function')setTimeout(f,1); };
F.prototype={ setOption:function(){return this;}, check:function(){return true;}, emitEvent:function(){return this;}, clearEvent:function(){return this;},
  on:function(d,f){ if(!d)later(f); return this; }, onDetected:function(){return this;}, onNotDetected:function(f){ later(f); return this; } };
['FuckAdBlock','BlockAdBlock','SniffAdBlock'].forEach(function(k){ var o=k.charAt(0).toLowerCase()+k.slice(1);
  try{ if(!(k in window))Object.defineProperty(window,k,{value:F,writable:true,configurable:true}); if(!(o in window))Object.defineProperty(window,o,{value:new F(),writable:true,configurable:true}); }catch(e){} });
})();"""

    /** The flags "ads.js" bait files set: present when the file ran, so it must look as if it did. */
    const val BAIT_FLAGS = "window.canRunAds=true;window.canShowAds=true;window.isAdBlockActive=false;"

    /** Amazon's bidder: answers "no bids" at once, so pages waiting for it go on. */
    const val APSTAG = """(function(){ var no=function(){}; var a={_getSlotIdToNameMapping:no,bids:no,debug:no,deleteId:no,init:function(c,f){ if(typeof f==='function')f(); },renderImp:no,rpa:no,setDisplayBids:no,targetingKeys:function(){return [];},upa:no,
fetchBids:function(o,f){ if(typeof f==='function')setTimeout(function(){f([]);},1); }}; var q=window.apstag&&window.apstag._Q; window.apstag=a;
if(Array.isArray(q))q.forEach(function(x){ try{ if(x&&a[x[0]])a[x[0]].apply(null,x[1]); }catch(e){} }); })();"""

    /** FingerprintJS 2 and 3: a made-up, always different answer. */
    const val FINGERPRINT = """(function(){ var id=function(){ return Array.from({length:4},function(){return Math.random().toString(16).slice(2,10);}).join(''); };
var F=function(){}; F.get=function(o,f){ f=f||o; if(typeof f==='function')setTimeout(function(){f([]);},1); }; F.getPromise=function(){return Promise.resolve([]);}; F.getV18=function(o,f){ f=f||o; if(typeof f==='function')f(id(),[]); }; F.x64hash128=id; F.prototype={get:F.get}; window.Fingerprint2=F;
var v={get:function(){return Promise.resolve({visitorId:id(),confidence:{score:0.5},components:{}});}}; window.FingerprintJS={load:function(){return Promise.resolve(v);},hashComponents:id}; })();"""
}
