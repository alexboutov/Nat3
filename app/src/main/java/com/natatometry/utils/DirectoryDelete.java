package com.natatometry.utils;

import com.natatometry.sensorcapture.SensorCsvFile;

import org.apache.log4j.Logger;

import java.io.File;

/**
 * Created by Keller Office on 3/28/2017.
 */

public class DirectoryDelete
{
    private final static Logger mLog = Logger.getLogger(DirectoryDelete.class);

    /**
     * Deletes the files of a folder, except the .csv.part file that a recording in progress is
     * writing (SensorCsvFile, plan of 2026-12-09).
     */
    public static void deleteDirectoryFiles(String dirPath)
    {
        String activePart = SensorCsvFile.activePartPath();
        String keepPath = (activePart != null) ? new File(activePart).getAbsolutePath() : null;

		/* delete each of the uploaded files in the log folder */
        File dir = new File (dirPath);

        if (dir.exists())
        {
			/* delete any files in the log directory */
            File[] files = dir.listFiles();
            if (files == null)
                return;
            for (File file : files)
            {
                if (keepPath != null && keepPath.equals(file.getAbsolutePath()))
                {
                    mLog.info("Not deleted, recording in progress: " + file);
                    continue;
                }
                // Delete each file
                if (!file.delete())
                {
                    // Failed to delete file
                    mLog.error("Failed to delete: "+file);
                }
            }
        }
    }


}
