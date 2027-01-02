package com.mundi.iptvplayer

import android.database.sqlite.SQLiteDatabaseLockedException
import kotlinx.coroutines.delay

/** Runs [block] as soon as a list or guide update lets go of the database; gives up after 5 minutes. */
internal suspend fun <T> whenDatabaseFree(waiting:suspend ()->Unit={},block:()->T):T{
 repeat(150){
  try{return block()}
  catch(e:SQLiteDatabaseLockedException){waiting();delay(2000)}
 }
 return block()
}
