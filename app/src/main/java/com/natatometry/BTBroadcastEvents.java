package com.natatometry;

public class BTBroadcastEvents
{
    /* BT connection status updates */
    public static final String BT_CONN_STATUS_BROADCAST = "com.natatometry.BT_STATUS";
    public static final String BT_CONN_STATUS = "bt_conn_status";
    public static final int BT_STATUS_CONNECTED = 0;
    public static final int BT_STATUS_DISCONNECTED = 1;
    public static final int BT_STATUS_CONNECTION_ERROR = 2;
    public static final int BT_STATUS_CONNECTING = 3;
    public static final int BT_STATUS_SCANNING_ADV = 4;
    public static final int BT_STATUS_RECONNECTED = 5;

    /**
     * Bluetooth address of the link that a connection status or a received message comes from.
     * On the video phone one link per sensor watch (two watches in one recording, 2026-12-09);
     * a broadcast without it comes from the single link of a watch or a sensor phone.
     */
    public static final String BT_DEV_ADDR = "bt_dev_addr";

    public static final String BT_DEV_EVENT = "bt_dev_event";
    public static final String BT_DEV_EVENT_DEV_ADDR = "bt_dev_event_dev_addr";
    public static final int BT_DEV_EVENT_DEV_DISCOVERED = 0;
    public static final int BT_DEV_EVENT_DEV_LOST = 1;

    /* BT rcv msg */
    public static final String BT_RCV_MSG_BROADCAST = "com.natatometry.BT_MSG";
    public static final String BT_RCV_MSG = "bt_msg";
    public static final String BT_RCV_MSG_LEN = "rcv_msg_len";

    /* BT rcv advertising events */
    public static final String BT_RCV_EVENT_BROADCAST = "com.natatometry.BT_EVENT";
    public static final String BT_ADV_EVENT = "bt_adv_event";
    public static final String BT_ADV_EVENT_DATA = "bt_adv_event_data";
    public static final String BT_ADV_EVENT_DEV_ADDR = "bt_adv_event_dev_addr";
}
