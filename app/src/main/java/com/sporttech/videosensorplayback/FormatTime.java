package com.sporttech.videosensorplayback;

import android.annotation.SuppressLint;

import java.text.DateFormat;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.TimeZone;

public class FormatTime
{
	@SuppressLint("DefaultLocale")
	public static String formatTime(float time)
	{
		DateFormat dateFormat;
		dateFormat = (time < 60) ? new SimpleDateFormat("ss.SS") : new SimpleDateFormat("mm:ss.SS");
		dateFormat.setTimeZone(TimeZone.getTimeZone("UTC"));
		Date date = new Date((long)(time*1000));
		return dateFormat.format(date);

//		if (time < 60)
//			return String.format("%.2f", time);
//		else
//		{
//			int tenths = (int)Math.round((time - Math.floor(time))*10);
//			int minutes = (int)Math.floor(time / 60.0f);
//			int seconds = (int)(time - minutes*60);
//
//			if (tenths == 10)
//			{
//				tenths = 9;
//			}
//
////			long timeInMs = (long) (time * 1000);
////			long tenths = (timeInMs + 50) / 100; // round
//////		    long hundredths = (timeInMs + 5) / 10; // round
//////		    long seconds = tenths / 100;
////		    long seconds = tenths / 10;
////		    long minutes = seconds / 60;
//
//		    if (minutes < 10)
//			    return String.format("%1$01d:%2$02d.%3$01d",
//			        minutes,
//			        seconds % 60,
//			        tenths % 10);
//		    else
//			    return String.format("%1$02d:%2$02d.%3$01d",
//				        minutes,
//				        seconds % 60,
//				        tenths % 10);
//		}
	}
}
