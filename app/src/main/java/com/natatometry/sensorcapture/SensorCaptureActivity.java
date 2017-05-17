package com.natatometry.sensorcapture;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.os.Bundle;
import android.os.IBinder;
import android.util.Log;
import android.view.MotionEvent;
import android.view.View;
import android.widget.CompoundButton;
import android.widget.Switch;
import android.widget.TextView;

import com.natatometry.BaseApp;
import com.natatometry.PeerDevComm;
import com.natatometry.R;


public class SensorCaptureActivity extends Activity implements PeerDevComm.PeerListener, NataDataCollectService.NataDataCollectListener
{
	private TextView mTextViewGravityXData;
	private TextView mTextViewGravityYData;
	private TextView mTextViewGravityZData;
	private TextView mTextViewMagXData;
	private TextView mTextViewMagYData;
	private TextView mTextViewMagZData;
	private TextView mTextViewLaXData;
	private TextView mTextViewLaYData;
	private TextView mTextViewLaZData;
	private Switch mSensorSwitch;
	private NataDataCollectService mDataCollSvc;

	public static String SENSOR_DATA_FILENAME = "sensorData.csv";

    @Override
    protected void onCreate(Bundle savedInstanceState) 
    {
        super.onCreate(savedInstanceState);
        
        setContentView(R.layout.sensor_capture_activity);
        
		mTextViewGravityXData = (TextView) findViewById(R.id.x_accel_value);
		mTextViewGravityYData = (TextView) findViewById(R.id.y_accel_value);
		mTextViewGravityZData = (TextView) findViewById(R.id.z_accel_value);

		//grab the display locations for the gyro data output
		mTextViewLaXData = (TextView) findViewById(R.id.x_gyro_value);
		mTextViewLaYData = (TextView) findViewById(R.id.y_gyro_value);
		mTextViewLaZData = (TextView) findViewById(R.id.z_gyro_value);

		//grab the display locations for the magnet data output
		mTextViewMagXData = (TextView) findViewById(R.id.x_mag_value);
		mTextViewMagYData = (TextView) findViewById(R.id.y_mag_value);
		mTextViewMagZData = (TextView) findViewById(R.id.z_mag_value);

		mSensorSwitch = (Switch) this.findViewById(R.id.processing_on_off);
		mSensorSwitch.setTag("TAG");  // set tag by default.

		// Add OnCheckedChangeListener.
		mSensorSwitch.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
			@Override
			public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
				if (mSensorSwitch.getTag() != null) {
					mSensorSwitch.setTag(null);
					return;
				}

				// Do your stuff here.
				if (isChecked) {
					mDataCollSvc.startCollection();
				}
				else {
					mDataCollSvc.stopCollection();
					mSensorSwitch.setEnabled(false);
				}
			}
		});

		// Add Touch listener.
		mSensorSwitch.setOnTouchListener(new View.OnTouchListener() {
			@Override
			public boolean onTouch(View v, MotionEvent event) {
				mSensorSwitch.setTag(null);
				return false;
			}
		});

		PeerDevComm pdc = ((BaseApp)getApplicationContext()).getPeerDevComm();
		if (pdc != null)
			pdc.setListener(SensorCaptureActivity.this);
	}

	@Override
	public void onResume() {
		super.onResume();
		bindService(new Intent(SensorCaptureActivity.this, NataDataCollectService.class), myNatCollConnection, Context.BIND_AUTO_CREATE);
	}

	@Override
	public void onDestroy() {
		if (myNatCollConnection != null) {
			unbindService(myNatCollConnection);
		}
		super.onDestroy();
	}
	@Override
	public void notifyPeerConnected() {}

	@Override
	public void receivePeerMsg(String msg) {
		if (msg.equals("START")) {
			runOnUiThread(new Runnable() {
				public void run() {
					mSensorSwitch.setTag("TAG");
					mSensorSwitch.setChecked(true);
					mDataCollSvc.startCollection();
				}
			});
		}
		else if (msg.equals("STOP")) {
			runOnUiThread(new Runnable() {
				public void run() {
					mSensorSwitch.setTag("TAG");
					mSensorSwitch.setChecked(false);
					mDataCollSvc.stopCollection();
				}
			});
		}
	}

	public void notifyData(float gx, float gy, float gz, float mx, float my, float mz, float lax, float lay, float laz) {
		mTextViewGravityXData.setText(String.valueOf(gx));
		mTextViewGravityYData.setText(String.valueOf(gy));
		mTextViewGravityZData.setText(String.valueOf(gz));
		mTextViewMagXData.setText(String.valueOf(mx));
		mTextViewMagYData.setText(String.valueOf(my));
		mTextViewMagZData.setText(String.valueOf(mz));
		mTextViewLaXData.setText(String.valueOf(lax));
		mTextViewLaYData.setText(String.valueOf(lay));
		mTextViewLaZData.setText(String.valueOf(laz));
	}
	/** Defines callbacks for service binding, passed to bindService() */
	private ServiceConnection myNatCollConnection = new ServiceConnection()
	{
		public void onServiceConnected(ComponentName className, IBinder binder)
		{
			mDataCollSvc = ((NataDataCollectService.LocalBinder) binder).getService();
			mDataCollSvc.setListener(SensorCaptureActivity.this);
			Log.d("sensor_cap", "Connected to Natatometery Data Collection Service");
		}

		public void onServiceDisconnected(ComponentName className)
		{
			Log.d("sensor_cap", "Disconnected from Natatometery Data Collection Service");
			mDataCollSvc = null;
		}
	};
}
