package com.mundi.iptvplayer

/**
 * The server only changes by hand. A drop or a failure retries the same host and the same
 * pinned IP; after several failures the screen says so.
 */
data class FailoverState(
 val servers:List<String>,
 val index:Int=0,
 val failures:Int=0,
 val pinnedIp:String?=null
){
 val current:String? get()=servers.getOrNull(index.coerceIn(0,(servers.size-1).coerceAtLeast(0)))
}

fun startFailover(servers:List<String>,savedIndex:Int,pinnedIp:String?):FailoverState{
 if(servers.isEmpty())return FailoverState(emptyList())
 val index=savedIndex.coerceIn(0,servers.lastIndex)
 return FailoverState(servers,index,0,if(index==savedIndex)pinnedIp else null)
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

fun onVpnUp(state:FailoverState)=state.copy(failures=0)

// The provider blocks for some minutes an account that shows up from another address.
const val STICKY_MS=30*60_000L
/** True while the last connection is recent enough that no other server may be drawn. */
fun sticky(lastSeen:Long,now:Long)=lastSeen>0 && now-lastSeen<STICKY_MS

private const val WARN_EVERY=3
fun onVpnFailure(state:FailoverState)=state.copy(failures=state.failures+1)
/** Another server of the list, drawn at random; null when there is only one. */
fun otherServer(size:Int,current:Int)=(0 until size).filter{it!=current}.randomOrNull()

/** True on the third failure in a row, and on every third one after it. */
fun shouldWarn(state:FailoverState)=state.failures>0 && state.failures%WARN_EVERY==0

/** True when the pinned IP should be kept. A blank answer means the pin did not reply. */
fun pinStillUsable(pinned:String?,answered:Boolean)=!pinned.isNullOrBlank() && answered
