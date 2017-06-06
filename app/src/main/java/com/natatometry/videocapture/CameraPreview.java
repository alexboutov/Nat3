package com.natatometry.videocapture;

import android.app.Activity;
import android.content.Context;
import android.hardware.Camera;
import android.view.Surface;
import android.view.SurfaceHolder;
import android.view.SurfaceView;

import org.apache.log4j.Logger;

import java.io.IOException;

public class CameraPreview extends SurfaceView implements SurfaceHolder.Callback
{
    private final Logger mLog = Logger.getLogger(CameraPreview.class);

    private SurfaceHolder mHolder;
    private Camera mCamera;
    private int mCameraId;
    private Activity mMyActivity;

    public CameraPreview(Context context, Camera camera, Activity activity)
    {
        super(context);
        mCamera = camera;
        mHolder = getHolder();
        mHolder.addCallback(this);
        mMyActivity = activity;
//		// deprecated setting, but required on Android versions prior to 3.0
//		mHolder.setType(SurfaceHolder.SURFACE_TYPE_PUSH_BUFFERS);
    }

    public void surfaceCreated(SurfaceHolder holder)
    {
        try
        {
            // create the surface and start camera preview
            if (mCamera != null)
            {
                mCamera.setPreviewDisplay(holder);
                mCamera.startPreview();
            }
        }
        catch (IOException e)
        {
            mLog.debug("Error setting camera preview: " + e.getMessage(), e);
        }
    }

    public void refreshCamera(Camera camera, int cameraId)
    {
        refreshCamera(camera, cameraId, 0);
    }

    public void refreshCamera(Camera camera, int cameraId, int degree)
    {
        if (mHolder.getSurface() == null)
        {
            // preview surface does not exist
            return;
        }

        // stop preview before making changes
        try
        {
            mCamera.stopPreview();
        } catch (Exception e)
        {
            // ignore: tried to stop a non-existent preview
        }

        // set preview size and make any resize, rotate or
        // reformatting changes here
        // start preview with new settings
        setCamera(camera);
        try
        {
            mCameraId = cameraId;
            setCameraDisplayOrientation(degree);
            mCamera.setPreviewDisplay(mHolder);
            mCamera.startPreview();
        }
        catch (Exception e)
        {
            mLog.error("Error starting camera preview: " + e.getMessage(), e);
        }
    }

    public void surfaceChanged(SurfaceHolder holder, int format, int w, int h)
    {
        // If your preview can change or rotate, take care of those events here.
        // Make sure to stop the preview before resizing or reformatting it.
        refreshCamera(mCamera, mCameraId);
    }

    public void setCamera(Camera camera)
    {
        //method to set a camera instance
        mCamera = camera;
    }

    @Override
    public void surfaceDestroyed(SurfaceHolder holder)
    {
        // TODO Auto-generated method stub
        // mCamera.release();
    }

    public void setCameraDisplayOrientation(int degrees)
    {
        Camera.CameraInfo info = new Camera.CameraInfo();

        Camera.getCameraInfo(mCameraId, info);
        int result;

        if (info.facing == Camera.CameraInfo.CAMERA_FACING_FRONT)
        {
            result = (info.orientation + degrees) % 360;
            result = (360 - result) % 360;  // compensate the mirror
        }
        else
        {  // back-facing
            result = (info.orientation - degrees + 360) % 360;
        }
        mCamera.setDisplayOrientation(result);
    }

    private void setCameraDisplayOrientation()
    {
        Camera.CameraInfo info = new Camera.CameraInfo();

        Camera.getCameraInfo(mCameraId, info);
        int rotation = mMyActivity.getWindowManager().getDefaultDisplay().getRotation();
        int degrees = 0;

        switch (rotation)
        {
            case Surface.ROTATION_0: degrees = 0; break;
            case Surface.ROTATION_90: degrees = 90; break;
            case Surface.ROTATION_180: degrees = 180; break;
            case Surface.ROTATION_270: degrees = 270; break;
        }

        int result;
        if (info.facing == Camera.CameraInfo.CAMERA_FACING_FRONT)
        {
            result = (info.orientation + degrees) % 360;
            result = (360 - result) % 360;  // compensate the mirror
        }
        else
        {  // back-facing
            result = (info.orientation - degrees + 360) % 360;
        }
        mCamera.setDisplayOrientation(result);
    }
}
