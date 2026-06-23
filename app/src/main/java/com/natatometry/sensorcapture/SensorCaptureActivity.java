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
import com.pubnub.api.models.consumer.pubsub.PNMessageResult;

import org.apache.log4j.Logger;


public class SensorCaptureActivity extends Activity implements PeerDevComm.PeerMsgListener, NataDataCollectService.NataDataCollectListener
{
    private final Logger mLog = Logger.getLogger(SensorCaptureActivity.class);

    public static final String RECORD_FILE_NAME_EXTRA = "record_file_name_extra";
	public static final String DURATION_EXTRA = "duration_extra";

	private TextView mTextViewGravityXData;
	private TextView mTextViewGravityYData;
	private TextView mTextViewGravityZData;
	private TextView mTextViewMagXData;
	private TextView mTextViewMagYData;
	private TextView mTextViewMagZData;
	private TextView mTextViewLaXData;
	private TextView mTextViewLaYData;
	private TextView mTextViewLaZData;
	private TextView mTextViewLaPData;
	private Swipe_Button_View mSensorStopButton;
	private String mSensorDataFileName;
	private NataDataCollectService mDataCollSvc;
	private int mDuration;
	private PowerManager.WakeLock mWakeLock;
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
		Intent serviceIntent = new Intent(SensorCaptureActivity.this, NataDataCollectService.class);
		startService(new Intent(SensorCaptureActivity.this, NataDataCollectService.class));
		bindService(serviceIntent, myNatCollConnection, Context.BIND_AUTO_CREATE);

		mWakeLock.acquire();
		PeerDevComm pdc = PeerDevComm.instance();
		pdc.setMsgListener(SensorCaptureActivity.this);
	}

	@Override
	public void onPause() {
		super.onPause();
	}

	@Override
	public void onDestroy() {
		if (myNatCollConnection != null) {
			unbindService(myNatCollConnection);
			stopService(new Intent(SensorCaptureActivity.this, NataDataCollectService.class));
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
								SensorCaptureActivity.this.finish();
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

	private void doStop() {
		mDataCollectionActive = false;
		mDataCollSvc.stopCollection();
//		mSensorStopButton.setVisibility(View.INVISIBLE);
		mWakeLock.release();
		SensorCaptureActivity.this.finish();
	}

	/** Defines callbacks for service binding, passed to bindService() */
	private ServiceConnection myNatCollConnection = new ServiceConnection()
	{
		public void onServiceConnected(ComponentName className, IBinder binder)
		{
			mDataCollSvc = ((NataDataCollectService.LocalBinder) binder).getService();
			mDataCollSvc.setListener(SensorCaptureActivity.this);
			mLog.debug("Connected to Natatometery Data Collection Service");
		}

		public void onServiceDisconnected(ComponentName className)
		{
			mLog.debug("Disconnected from Natatometery Data Collection Service");
			mDataCollSvc = null;
		}
	};
}
