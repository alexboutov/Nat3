package com.natatometry.utils;

import android.graphics.Bitmap;

import org.apache.log4j.Logger;
import org.opencv.android.Utils;
import org.opencv.core.Core;
import org.opencv.core.Mat;
import org.opencv.core.MatOfPoint;
import org.opencv.core.MatOfPoint2f;
import org.opencv.core.Point;
import org.opencv.core.Rect;
import org.opencv.core.Scalar;
import org.opencv.core.Size;
import org.opencv.imgproc.Imgproc;

import java.util.ArrayList;
import java.util.List;

/**
 * Created by Keller Office on 3/28/2017.
 */

public class LedOnOffDetector
{
    private final Logger mLog = Logger.getLogger(LedOnOffDetector.class);
    private Bitmap mProcessedImg;

    public LedOnOffDetector()
    {
        mLog.info("Instantiated new " + this.getClass());
    }

    //    public int process(CvCameraViewFrame inputFrame, Rect roi)
    public int process(Mat inputFrame, Rect roi)
    {
        int numLedsDetected = 0;

        // turns one channel (grey) image
        Mat imgToProcess = new Mat();
        inputFrame.copyTo(imgToProcess);
        Imgproc.cvtColor(imgToProcess, imgToProcess, Imgproc.COLOR_BGR2GRAY);  //use for rgba (absdiff)
//    	Mat imgToProcess = inputFrame.gray();

        // select the region of interest to process on
        Mat roiImg = new Mat(imgToProcess, roi);

        // Gaussian blur to increase region to be considered for brightness detection and eliminate noise
        Imgproc.dilate(roiImg, roiImg, new Mat());
        Size s = new Size(11,11);
        Imgproc.GaussianBlur(roiImg, imgToProcess, s, 0);

        // detect the brightest point in the image and use that to set the threshold
        Core.MinMaxLocResult mm = Core.minMaxLoc(roiImg);
        mLog.error("MINMAX: " + Double.toString(mm.maxVal));
        double thresh = 220.0;//(int)(0.95 * mm.maxVal);
        Imgproc.threshold(roiImg, roiImg, thresh, 255, Imgproc.THRESH_BINARY);

        // find the LED and draw a rectangle around it
        numLedsDetected = findLed(roiImg);
        mLog.error("Num bright spots detected: " + numLedsDetected);

        // convert to bitmap for display
        mProcessedImg = Bitmap.createBitmap(roiImg.cols(), roiImg.rows(), Bitmap.Config.ARGB_8888);
        Utils.matToBitmap(roiImg, mProcessedImg);

        // draw the bounding box for the ROI
        Imgproc.rectangle(inputFrame, roi.tl(), roi.br(), new Scalar(255, 0, 0),0, 8, 0);

        return numLedsDetected;
    }

    public Bitmap getProcessedImg()
    {
        return mProcessedImg;
    }

    private int findLed(Mat img)
    {
        List<MatOfPoint> contours = new ArrayList<MatOfPoint>();
        Point offset = new Point(0, 0);
        Imgproc.findContours(img, contours, new Mat(), Imgproc.RETR_EXTERNAL, Imgproc.CHAIN_APPROX_NONE, offset);
        MatOfPoint2f approxCurve = new MatOfPoint2f();

        //For each contour found
        for (int i=0; i<contours.size(); i++)
        {
            //Convert contours(i) from MatOfPoint to MatOfPoint2f
            MatOfPoint2f contour2f = new MatOfPoint2f( contours.get(i).toArray() );
            //Processing on mMOP2f1 which is in type MatOfPoint2f
            double approxDistance = Imgproc.arcLength(contour2f, true)*0.02;
            Imgproc.approxPolyDP(contour2f, approxCurve, approxDistance, true);

            //Convert back to MatOfPoint
            MatOfPoint points = new MatOfPoint( approxCurve.toArray() );

            // Get bounding rect of contour
            Rect rect = Imgproc.boundingRect(points);

            // draw enclosing rectangle (all same color, but you could use variable i to make them unique)
            Imgproc.rectangle(img, rect.tl(), rect.br(), new Scalar(255, 0, 0), 1, 8,0);
        }

        return contours.size();
    }
}
