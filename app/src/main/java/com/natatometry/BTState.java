package com.natatometry;

public enum BTState
{
    BT_STATE_NONE,			// BT service is not running
    BT_STATE_SCAN_ADV,		// service is scanning BLE advertisements
    BT_STATE_DISCONNECTED,	// no active connection
    BT_STATE_CONNECTING,	// now initiating an outgoing connection
    BT_STATE_CONNECTED		// now connected to a remote device
}
