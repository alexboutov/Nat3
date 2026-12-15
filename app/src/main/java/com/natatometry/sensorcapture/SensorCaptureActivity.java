package com.natatometry.sensorcapture;

import android.view.View;

/** SensorCaptureActivity, the last of 2 classes, each extending the one before: SensorCaptureActivityPart01 >
 * SensorCaptureActivity. Split on 2026-12-15 (code moved, not changed). This part: receivePeerData, notifyData,
 * doStop.
 */
public class SensorCaptureActivity extends SensorCaptureActivityPart01 {

	@Override
	public void receivePeerData(byte[] data, int len) {}

	public void notifyData(final float gx, final float gy, final float gz, final float mx, final float my, final float mz, final float lax, final float lay, final float laz, final float P) {
		runOnUiThread(new Runnable() {
			public void run() {
				mTextViewGravityXData.setText(String.valueOf(gx));
				mTextViewGravityYData.setText(String.valueOf(gy));
				mTextViewGravityZData.setText(String.valueOf(gz));
				mTextViewMagXData.setText(String.valueOf(mx));
				mTextViewMagYData.setText(String.valueOf(my));
				mTextViewMagZData.setText(String.valueOf(mz));
				mTextViewLaXData.setText(String.valueOf(lax));
				mTextViewLaYData.setText(String.valueOf(lay));
				mTextViewLaZData.setText(String.valueOf(laz));
				mTextViewLaPData.setText(String.valueOf(P));
			}
		});
	}

	void doStop() {
		mDataCollectionActive = false;
		mDataCollSvc.stopCollection();
//		mSensorStopButton.setVisibility(View.INVISIBLE);
		mWakeLock.release();
		SensorCaptureActivity.this.finish();
	}
}
