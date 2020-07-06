package com.natatometry;

import android.app.Application;
import android.content.Context;

/**
 * Created by Keller on 3/21/2017.
 */

public class BaseApp extends Application {
    private static BaseApp mInstance;

    public static BaseApp instance()
    {
        return mInstance;
    }

    public static Context getContext()
    {
        return mInstance.getApplicationContext();
    }

    @Override
    public void onCreate() {
        mInstance = this;
        super.onCreate();
    }
}
