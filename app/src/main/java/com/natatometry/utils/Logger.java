package com.natatometry.utils;

import org.apache.log4j.Level;

import de.mindpipe.android.logging.log4j.LogConfigurator;

import static android.os.Environment.getExternalStorageDirectory;

/**
 * Created by Keller Office on 6/3/2017.
 */

public class Logger {

    public static void configureLogger() {
        final LogConfigurator logConfigurator = new LogConfigurator();

        /* open the new log file and set the logging levels */
        logConfigurator.setFileName(getExternalStorageDirectory().getAbsolutePath() + "/Android/data/com.natatometry/logFile.txt");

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
