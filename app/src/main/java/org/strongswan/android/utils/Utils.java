/*
 * Copyright (C) 2014-2019 Tobias Brunner
 * Copyright (C) secunet Security Networks AG
 *
 * StrongSwan JNI helper. Only the native entry points required by libandroidbridge
 * are kept. GPLv2 or later, compatible with Mundi's GPLv3.
 */
package org.strongswan.android.utils;

public class Utils
{
 public native static boolean isProposalValid(boolean ike, String proposal);
 private native static byte[] parseInetAddressBytes(String address);
}
