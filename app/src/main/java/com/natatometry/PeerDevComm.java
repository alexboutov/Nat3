package com.natatometry;


/**
 * Created by Keller Office on 3/21/2017.
 */
/** PeerDevComm, the last of 5 classes, each extending the one before: PeerDevCommPart01 > PeerDevCommPart02 >
 * PeerDevCommPart03 > PeerDevCommPart04 > PeerDevComm. Split on 2026-12-15 (code moved, not changed). This part:
 * constructor.
 */
public class PeerDevComm extends PeerDevCommPart04 {

    PeerDevComm() {
        this(null);
    }

    PeerDevComm(String linkAddr) {
        mLinkAddr = linkAddr;
    }
}
