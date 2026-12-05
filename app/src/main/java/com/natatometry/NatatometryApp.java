package com.natatometry;

import android.Manifest;
import android.app.AlertDialog;
import android.app.UiModeManager;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.net.Uri;
import android.os.Environment;
import android.provider.Settings;
import android.os.Build;
import android.os.Bundle;
import androidx.core.app.ActivityCompat;
import androidx.appcompat.app.AppCompatActivity;

import org.apache.log4j.Level;
import org.apache.log4j.Logger;

import java.io.File;

import de.mindpipe.android.logging.log4j.LogConfigurator;

public class NatatometryApp extends AppCompatActivity {

    private final Logger mLog = Logger.getLogger(NatatometryApp.class);

    private static boolean mHasItRun = false;
    private String[] mPermissions = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
            ? new String[]{
                    Manifest.permission.BLUETOOTH_CONNECT,
                    Manifest.permission.BLUETOOTH_SCAN,
                    Manifest.permission.BLUETOOTH_ADVERTISE,
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION}
            : new String[]{Manifest.permission.WRITE_EXTERNAL_STORAGE};
    private final int PERMISSION_ALL = 101;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
//        setContentView(R.layout.main_activity);

        if (!mHasItRun)
        {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                if (!Environment.isExternalStorageManager()) {
                    startActivity(new Intent(
                            Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                            Uri.parse("package:" + getPackageName())));
                    finish();
                } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !hasPermissions()) {
                    ActivityCompat.requestPermissions(this, mPermissions, PERMISSION_ALL);
                } else {
                    doInitApp(false);
                }
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                if (!hasPermissions()) {
                    ActivityCompat.requestPermissions(this, mPermissions, PERMISSION_ALL);
                } else {
                    doInitApp(false);
                }
            } else {
                doInitApp(false);
            }
        } else {
            Intent intent;

            UiModeManager uiModeManager = (UiModeManager) getSystemService(UI_MODE_SERVICE);
            if(BuildConfig.FLAVOR.equals("watch"))
            {
                intent = new Intent(NatatometryApp.this, WearableMainActivity.class);
            } else {
                intent = new Intent(NatatometryApp.this, MainActivity.class);
            }
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            startActivity(intent);
            NatatometryApp.this.finish();
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        switch (requestCode) {
            case PERMISSION_ALL:
                if (grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                    doInitApp(true);
                } else {
                    AlertDialog.Builder builder = new AlertDialog.Builder(this);
                    builder.setMessage("Firebelly App cannot run without the requested permissions")
                            .setCancelable(false)
                            .setPositiveButton("OK", new DialogInterface.OnClickListener() {
                                public void onClick(DialogInterface dialog, int id) {
                                    //do things
                                }
                            });
                    AlertDialog alert = builder.create();
                    alert.show();
                }
                break;
            default:
                super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        }
    }

    public boolean hasPermissions() {
        if (mPermissions != null) {
            for (String permission : mPermissions) {
                if (ActivityCompat.checkSelfPermission(NatatometryApp.this, permission) != PackageManager.PERMISSION_GRANTED) {
                    return false;
                }
            }
        }
        return true;
    }

    private void doInitApp(boolean launchMainActivity) {
        mHasItRun = true;

        try {
            Constants.init(NatatometryApp.this);
        } catch (Exception e) {
            e.printStackTrace();
        }

        try {
            //configure logging
            configureLogger();
        } catch (Exception e) {
            e.printStackTrace();
        }

        try {
            mLog.info("*******************************************************************************");
            mLog.info("Natatometry App software version: " + this.getPackageManager().getPackageInfo(this.getPackageName(), 0).versionName);

            String manufacturer = Build.MANUFACTURER;
            String model = Build.MODEL;
            int version = Build.VERSION.SDK_INT;
            String versionRelease = Build.VERSION.RELEASE;

            mLog.info("Device manufacturer: " + manufacturer
                    + " \n model: " + model
                    + " \n version: " + version
                    + " \n versionRelease: " + versionRelease
            );
        } catch (Exception e) {
            mLog.error("Exception retrieving app/device info", e);
        }

        Intent intent;

        UiModeManager uiModeManager = (UiModeManager) getSystemService(UI_MODE_SERVICE);
        if (uiModeManager.getCurrentModeType() == Configuration.UI_MODE_TYPE_WATCH) {
            intent = new Intent(NatatometryApp.this, WearableMainActivity.class);
        } else {
            intent = new Intent(NatatometryApp.this, MainActivity.class);
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        startActivity(intent);
        NatatometryApp.this.finish();
    }
    private void configureLogger() {
        final LogConfigurator logConfigurator = new LogConfigurator();

        /* open the new log file and set the logging levels */
        logConfigurator.setFileName(Constants.APP_DIR_ABSOLUTE_PATH + File.separator + Constants.APP_LOG_FILE);

        logConfigurator.setRootLevel(Level.INFO);  //change to ALL for debugging

        // Set log level of a specific logger
        logConfigurator.setLevel("org.apache",Level.INFO);
        logConfigurator.configure();
        logConfigurator.setUseFileAppender(true);
        logConfigurator.setFilePattern("%d %-5p [%c{2}] %m\r\n");
        logConfigurator.setMaxFileSize(1024 * 1024);
        logConfigurator.setMaxBackupSize(2);
        logConfigurator.setImmediateFlush(true);
        logConfigurator.configure();
    }
}
