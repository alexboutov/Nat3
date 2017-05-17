package com.natatometry.videocapture;

import android.graphics.Bitmap;

import org.opencv.android.Utils;
import org.opencv.core.Core;
import org.opencv.core.CvType;
import org.opencv.core.Mat;
import org.opencv.core.MatOfPoint;
import org.opencv.core.MatOfPoint2f;
import org.opencv.core.Point;
import org.opencv.core.Rect;
import org.opencv.core.Scalar;
import org.opencv.core.Size;
import org.opencv.imgproc.Imgproc;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * Created by Keller Office on 3/27/2017.
 */

public class ColorLedDetector
{
    // Lower and Upper bounds for range checking in HSV color space
    private Scalar mLowerBound = new Scalar(0);
    private Scalar mUpperBound = new Scalar(0);
    // Minimum contour area in percent for contours filtering
    private static double mMinContourArea = 0.1;
    // Color radius for range checking in HSV color space
    private Scalar mColorRadius = new Scalar(10,15,50,0);
    private Mat mSpectrum = new Mat();
    private List<MatOfPoint> mContours = new ArrayList<MatOfPoint>();
    private Bitmap mProcessedImg;

    // Cache
    Mat mPyrDownMat = new Mat();
    Mat mHsvMat = new Mat();
    Mat mMask = new Mat();
    Mat mDilatedMask = new Mat();
    Mat mHierarchy = new Mat();

    public void setColorRadius(Scalar radius)
    {
        mColorRadius = radius;
    }

    public void setHsvColor(Scalar hsvColor)
    {
        double minH = (hsvColor.val[0] >= mColorRadius.val[0]) ? hsvColor.val[0]-mColorRadius.val[0] : 0;
        double maxH = (hsvColor.val[0]+mColorRadius.val[0] <= 255) ? hsvColor.val[0]+mColorRadius.val[0] : 255;

        mLowerBound.val[0] = minH;
        mUpperBound.val[0] = maxH;

        mLowerBound.val[1] = hsvColor.val[1] - mColorRadius.val[1];
        mUpperBound.val[1] = hsvColor.val[1] + mColorRadius.val[1];

        mLowerBound.val[2] = hsvColor.val[2] - mColorRadius.val[2];
        mUpperBound.val[2] = hsvColor.val[2] + mColorRadius.val[2];

        mLowerBound.val[3] = 0;
        mUpperBound.val[3] = 255;

        Mat spectrumHsv = new Mat(1, (int)(maxH-minH), CvType.CV_8UC3);

        for (int j = 0; j < maxH-minH; j++) {
            byte[] tmp = {(byte)(minH+j), (byte)255, (byte)255};
            spectrumHsv.put(0, j, tmp);
        }

        Imgproc.cvtColor(spectrumHsv, mSpectrum, Imgproc.COLOR_HSV2RGB_FULL, 4);
    }

    public Mat getSpectrum()
    {
        return mSpectrum;
    }

    public void setMinContourArea(double area)
    {
        mMinContourArea = area;
    }

    public boolean ledFound(Mat rgbaImage)
    {
        Rect roi = null;

        Imgproc.pyrDown(rgbaImage, mPyrDownMat);
        Imgproc.pyrDown(mPyrDownMat, mPyrDownMat);

        Imgproc.cvtColor(mPyrDownMat, mHsvMat, Imgproc.COLOR_RGB2HSV_FULL);

        Core.inRange(mHsvMat, mLowerBound, mUpperBound, mMask);
        Imgproc.dilate(mMask, mDilatedMask, new Mat());

        mProcessedImg = Bitmap.createBitmap(mMask.cols(), mMask.rows(), Bitmap.Config.ARGB_8888);
        Utils.matToBitmap(mMask, mProcessedImg);

        List<MatOfPoint> contours = new ArrayList<MatOfPoint>();

        Imgproc.findContours(mDilatedMask, contours, mHierarchy, Imgproc.RETR_EXTERNAL, Imgproc.CHAIN_APPROX_SIMPLE);

        // Find max contour area
        double maxArea = 0;
        Iterator<MatOfPoint> each = contours.iterator();
        while (each.hasNext()) {
            MatOfPoint wrapper = each.next();
            double area = Imgproc.contourArea(wrapper);
            if (area > maxArea)
                maxArea = area;
        }

        // Filter contours by area and resize to fit the original image size
        mContours.clear();
        each = contours.iterator();
        while (each.hasNext()) {
            MatOfPoint contour = each.next();
            if (Imgproc.contourArea(contour) > mMinContourArea*maxArea) {
                Core.multiply(contour, new Scalar(4,4), contour);
                mContours.add(contour);
            }
        }

        // get bounding rectangle for contour
        Point offset = new Point(0, 0);
        MatOfPoint2f approxCurve = new MatOfPoint2f();
        double maxRoiBrightness = 0;

        //For each contour found
        for (int i=0; i<mContours.size(); i++)
        {
            //Convert contours(i) from MatOfPoint to MatOfPoint2f
            MatOfPoint2f contour2f = new MatOfPoint2f( mContours.get(i).toArray() );
            //Processing on mMOP2f1 which is in type MatOfPoint2f
            double approxDistance = Imgproc.arcLength(contour2f, true)*0.02;
            Imgproc.approxPolyDP(contour2f, approxCurve, approxDistance, true);

            //Convert back to MatOfPoint
            MatOfPoint points = new MatOfPoint( approxCurve.toArray() );

            // Get bounding rect of contour
            Rect tempRoi = Imgproc.boundingRect(points);
            double roiBr = roiBrightness(rgbaImage, tempRoi);
            if (roiBr > maxRoiBrightness)
            {
                maxRoiBrightness = roiBr;
                roi = tempRoi;
            }

//            roi.x = ((roi.x - 30) >= 0) ? (roi.x - 30) : 0;
//            roi.y = ((roi.y - 30) >= 0) ? (roi.y - 30) : 0;
//            roi.width = ((roi.width + 150) < rgbaImage.cols()) ? (roi.width + 150) : roi.width;
//            roi.height= ((roi.height + 150) < rgbaImage.rows()) ? (roi.height + 150) : roi.height;
        }

        if (roi != null)
        {
            // draw enclosing rectangle (all same color, but you could use variable i to make them unique)
            Imgproc.rectangle(rgbaImage, roi.tl(), roi.br(), new Scalar(255, 0, 0), 1, 8,0);
        }

        // draw contours, convert to bitmap for display
//        Imgproc.drawContours(rgbaImage, mContours, -1, new Scalar(255,0,0,255));
//    	mProcessedImg = Bitmap.createBitmap(rgbaImage.cols(), rgbaImage.rows(), Bitmap.Config.ARGB_8888);
//        Utils.matToBitmap(rgbaImage, mProcessedImg);

//        String filename = "/Android/data/com.natatometry/" + "out.png";
//        File sd = Environment.getExternalStorageDirectory();
//        File dest = new File(sd, filename);
//
//        try {
//            FileOutputStream out = new FileOutputStream(dest);
//            mProcessedImg.compress(Bitmap.CompressFormat.PNG, 90, out);
//            out.flush();
//            out.close();
//        } catch (Exception e) {
//            e.printStackTrace();
//        }

        return (mContours.size() > 0);
    }

    public List<MatOfPoint> getContours()
    {
        return mContours;
    }

    public boolean isLedDetected()
    {
        return mContours.size() > 0;
    }

    public Bitmap getProcessedImg()
    {
        return mProcessedImg;
    }

    private double roiBrightness(Mat rgbaImage, Rect roi)
    {
        // turns one channel (grey) image
        Mat imgToProcess = new Mat();
        rgbaImage.copyTo(imgToProcess);
        Imgproc.cvtColor(imgToProcess, imgToProcess, Imgproc.COLOR_BGR2GRAY);

        // select the region of interest to process on
        Mat roiImg = new Mat(imgToProcess, roi);

        // Gaussian blur to increase region to be considered for brightness detection and eliminate noise
        Imgproc.dilate(roiImg, roiImg, new Mat());
        Size s = new Size(11,11);
        Imgproc.GaussianBlur(roiImg, imgToProcess, s, 0);

        // detect the brightest point in the image
        Core.MinMaxLocResult mm = Core.minMaxLoc(roiImg);
        return mm.maxVal;
    }
}
