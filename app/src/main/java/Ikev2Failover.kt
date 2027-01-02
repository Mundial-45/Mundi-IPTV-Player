package com.mundi.iptvplayer

/**
 * Sticky server choice. The list order is the user's order.
 * A drop retries the same host and the same pinned IP. The next host is used
 * only after [threshold] failures in a row.
 */
data class FailoverState(
 val servers:List<String>,
 val index:Int=0,
 val failures:Int=0,
 val pinnedIp:String?=null,
 val switchedTo:String?=null
){
 val current:String? get()=servers.getOrNull(index.coerceIn(0,(servers.size-1).coerceAtLeast(0)))
}

fun startFailover(servers:List<String>,savedIndex:Int,returnToFirst:Boolean,pinnedIp:String?):FailoverState{
 if(servers.isEmpty())return FailoverState(emptyList())
 val index=if(returnToFirst)0 else savedIndex.coerceIn(0,servers.lastIndex)
 val pin=if(index==savedIndex)pinnedIp else null
 return FailoverState(servers,index,0,pin)
}

/** Address to dial: the pinned IP while one is stored, otherwise the hostname. */
fun dialTarget(state:FailoverState)=state.pinnedIp?.takeIf{it.isNotBlank()} ?: state.current

fun pinAddress(state:FailoverState,ip:String):FailoverState{
 val clean=ip.trim()
 if(clean.isEmpty())return state
 // Keep the first address. A later lookup must not replace a pin that still belongs to this host.
 if(!state.pinnedIp.isNullOrBlank())return state
 return state.copy(pinnedIp=clean)
}

fun onVpnUp(state:FailoverState)=state.copy(failures=0,switchedTo=null)

// The provider blocks for some minutes an account that shows up from another address.
const val STICKY_MS=30*60_000L
/** True while the last connection is recent enough that the server must not change by itself. */
fun sticky(lastSeen:Long,now:Long)=lastSeen>0 && now-lastSeen<STICKY_MS

fun onVpnFailure(state:FailoverState,threshold:Int=3,stay:Boolean=false):FailoverState{
 if(state.servers.isEmpty())return state
 val fails=state.failures+1
 val limit=threshold.coerceIn(2,8)
 if(stay || fails<limit || state.index>=state.servers.lastIndex)return state.copy(failures=fails,switchedTo=null)
 val next=state.index+1
 return state.copy(index=next,failures=0,pinnedIp=null,switchedTo=state.servers[next])
}

/** True when the pinned IP should be kept. A blank answer means the pin did not reply. */
fun pinStillUsable(pinned:String?,answered:Boolean)=!pinned.isNullOrBlank() && answered
