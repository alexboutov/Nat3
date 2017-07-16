package com.natatometry.sensorcapture;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.os.Bundle;
import android.os.IBinder;
import android.os.PowerManager;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;

import com.natatometry.PeerDevComm;
import com.natatometry.R;
import com.pubnub.api.models.consumer.pubsub.PNMessageResult;

import org.apache.log4j.Logger;


public class SensorCaptureActivity extends Activity implements PeerDevComm.PeerMsgListener, NataDataCollectService.NataDataCollectListener
{
    private final Logger mLog = Logger.getLogger(SensorCaptureActivity.class);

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
	private Button mSensorStopButton;
	private NataDataCollectService mDataCollSvc;
	private PowerManager.WakeLock mWakeLock;

	public static String SENSOR_DATA_FILENAME = "sensorData.csv";

    @Override
    protected void onCreate(Bundle savedInstanceState) 
    {
        super.onCreate(savedInstanceState);
        
        setContentView(R.layout.sensor_capture_activity);
        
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

		mSensorStopButton = (Button) this.findViewById(R.id.processing_on_off);
		mSensorStopButton.setVisibility(View.INVISIBLE);

		mSensorStopButton.setOnClickListener(new View.OnClickListener() {
			public void onClick(View v) {
				mDataCollSvc.stopCollection();

				// generateVelocityData();
				mSensorStopButton.setVisibility(View.INVISIBLE);
				mWakeLock.release();
			}
		});

		PowerManager pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
		mWakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Sensors");
	}

	@Override
	public void onResume() {
		super.onResume();
		bindService(new Intent(SensorCaptureActivity.this, NataDataCollectService.class), myNatCollConnection, Context.BIND_AUTO_CREATE);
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
		}
		super.onDestroy();
	}

	@Override
	public void receivePeerMsg(PNMessageResult msg) {
		if (msg.getMessage().getAsString().equals("START")) {
			runOnUiThread(new Runnable() {
				public void run() {
					mDataCollSvc.startCollection();
					mSensorStopButton.setVisibility(View.VISIBLE);
				}
			});
		}
	}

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
