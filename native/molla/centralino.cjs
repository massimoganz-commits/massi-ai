const aedes=require('aedes')(),{WebSocketServer,createWebSocketStream}=require('ws'),http=require('http');
const s=http.createServer();new WebSocketServer({server:s,handleProtocols:()=>'mqtt'}).on('connection',(w,r)=>aedes.handle(createWebSocketStream(w),r));
const P=+(process.env.PERDE||0);aedes.authorizeForward=(c,p)=>P&&Math.random()<P?null:p;s.listen(+process.argv[2],()=>console.log('su'));
