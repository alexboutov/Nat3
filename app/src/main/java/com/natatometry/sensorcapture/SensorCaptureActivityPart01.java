package com.natatometry.sensorcapture;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.PowerManager;
import android.view.View;
import android.widget.TextView;
import com.agik.swipe_button.Controller.OnSwipeCompleteListener;
import com.agik.swipe_button.View.Swipe_Button_View;
import com.natatometry.Constants;
import com.natatometry.PeerDevComm;
import com.natatometry.R;
import org.apache.log4j.Logger;

/** SensorCaptureActivity, part 1 of 2 (code moved from SensorCaptureActivity.java on 2026-12-15, not changed):
 * the fields, onCreate, onResume, onPause, onDestroy, onBackPressed, receivePeerMsg.
 */
public abstract class SensorCaptureActivityPart01 extends Activity implements PeerDevComm.PeerMsgListener, NataDataCollectService.NataDataCollectListener {
    abstract void doStop();  // implemented in a later part
    final Logger mLog = Logger.getLogger(SensorCaptureActivity.class);

    public static final String RECORD_FILE_NAME_EXTRA = "record_file_name_extra";
	public static final String DURATION_EXTRA = "duration_extra";

	TextView mTextViewGravityXData;
	TextView mTextViewGravityYData;
	TextView mTextViewGravityZData;
	TextView mTextViewMagXData;
	TextView mTextViewMagYData;
	TextView mTextViewMagZData;
	TextView mTextViewLaXData;
	TextView mTextViewLaYData;
	TextView mTextViewLaZData;
	TextView mTextViewLaPData;
	Swipe_Button_View mSensorStopButton;
	String mSensorDataFileName;
	NataDataCollectService mDataCollSvc;
	int mDuration;
	PowerManager.WakeLock mWakeLock;
	public static boolean mDataCollectionActive;

    @Override
    protected void onCreate(Bundle savedInstanceState) 
    {
        super.onCreate(savedInstanceState);
        
        setContentView(R.layout.sensor_capture_activity);

		mDataCollectionActive = false;

		mTextViewGravityXData = (TextView) findViewById(R.id.x_gravity_value);
		mTextViewGravityYData = (TextView) findViewById(R.id.y_gravity_value);
		mTextViewGravityZData = (TextView) findViewById(R.id.z_gravity_value);

		//grab the display locations for the magnet data output
		mTextViewMagXData = (TextView) findViewById(R.id.x_mag_value);
		mTextViewMagYData = (TextView) findViewById(R.id.y_mag_value);
		mTextViewMagZData = (TextView) findViewById(R.id.z_mag_value);

		//grab the display locations for the gyro data output
		mTextViewLaXData = (TextView) findViewById(R.id.x_accel_value);
		mTextViewLaYData = (TextView) findViewById(R.id.y_accel_value);
		mTextViewLaZData = (TextView) findViewById(R.id.z_accel_value);
		// LaP - Linear Acceleration [P]rojected  onto forward direction, i.e. AZIMUTH of the pool.
		mTextViewLaPData = (TextView) findViewById(R.id.P_accel_value);

		mSensorStopButton = (Swipe_Button_View) findViewById(R.id.processing_on_off);
		mSensorStopButton.setVisibility(View.INVISIBLE);

		/* swipe button: https://github.com/gratusik/AGIKSwipeButton?utm_source=android-arsenal.com&utm_medium=referral&utm_campaign=7213 */
		mSensorStopButton.setOnSwipeCompleteListener_forward_reverse(new OnSwipeCompleteListener() {
			@Override
			public void onSwipe_Forward(Swipe_Button_View swipeView) {
				doStop();
			}
			@Override
			public void onSwipe_Reverse(Swipe_Button_View swipeView) {
				//inactive function
			}
		});

		mSensorDataFileName = getIntent().getStringExtra(RECORD_FILE_NAME_EXTRA);
		mDuration = getIntent().getIntExtra(DURATION_EXTRA, 0);

		PowerManager pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
		mWakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK | PowerManager.ACQUIRE_CAUSES_WAKEUP, "NatApp:Sensors");
}

	@Override
	public void onResume() {
		super.onResume();
		Intent serviceIntent = new Intent(SensorCaptureActivityPart01.this, NataDataCollectService.class);
		startService(new Intent(SensorCaptureActivityPart01.this, NataDataCollectService.class));
		bindService(serviceIntent, myNatCollConnection, Context.BIND_AUTO_CREATE);

		mWakeLock.acquire();
		PeerDevComm pdc = PeerDevComm.instance();
		pdc.setMsgListener(SensorCaptureActivityPart01.this);
	}

	@Override
	public void onPause() {
		super.onPause();
	}

	@Override
	public void onDestroy() {
		if (myNatCollConnection != null) {
			unbindService(myNatCollConnection);
			stopService(new Intent(SensorCaptureActivityPart01.this, NataDataCollectService.class));
		}
		super.onDestroy();
	}

	@Override
	public void onBackPressed() {
		if (!mDataCollectionActive)
			super.onBackPressed();
	}

	@Override
	public void receivePeerMsg(String msg) {
    	String cmd = msg;

		if (cmd.equals(Constants.START_SENSORS_CMD)) {
			mDataCollectionActive = true;
			PeerDevComm.instance().sendMsg(Constants.START_SENSORS_ACK);
			runOnUiThread(new Runnable() {
				public void run() {
					if (mDuration != 0) {
						mSensorStopButton.setVisibility(View.INVISIBLE);
						Handler handler = new Handler();
						Runnable runnable = new Runnable(){
							public void run() {
								mDataCollectionActive = false;
								mDataCollSvc.stopCollection();
								try {
									mWakeLock.release();
								} catch (Exception ex) {

								}
								SensorCaptureActivityPart01.this.finish();
							}
						};
						handler.postDelayed(runnable, mDuration);
					} else {
						mSensorStopButton.setVisibility(View.VISIBLE);
					}

					mDataCollSvc.startCollection(Constants.DATA_DIR + "/" + mSensorDataFileName, false);
				}
			});
		} else if (cmd.equals(Constants.SENSOR_DEV_CHECK)){
			PeerDevComm.instance().sendMsg(Constants.SENSOR_DEV_CHECK_RESP);
		} else if (cmd.equals(Constants.SENSOR_CAPTURE_STOP_CMD)){
			doStop();
			PeerDevComm.instance().sendMsg(Constants.SENSOR_CAPTURE_STOP_RESP);
		} else if  (cmd.contains(Constants.RETRIEVE_SENSOR_FILE_CMD)) {
			PeerDevComm.instance().sendMsg(Constants.READ_FILE_ERROR_BUSY);
		}
	}

	/** Defines callbacks for service binding, passed to bindService() */
	ServiceConnection myNatCollConnection = new ServiceConnection()
	{
		public void onServiceConnected(ComponentName className, IBinder binder)
		{
			mDataCollSvc = ((NataDataCollectService.LocalBinder) binder).getService();
			mDataCollSvc.setListener(SensorCaptureActivityPart01.this);
			mLog.debug("Connected to Natatometery Data Collection Service");
		}

		public void onServiceDisconnected(ComponentName className)
		{
			mLog.debug("Disconnected from Natatometery Data Collection Service");
			mDataCollSvc = null;
		}
	};
}
