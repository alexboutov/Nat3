package com.natatometry.utils;

import android.util.Log;

import java.io.File;

/**
 * Created by Keller Office on 3/28/2017.
 */

public class DirectoryDelete
{
    public static void deleteDirectoryFiles(String dirPath)
    {
		/* delete each of the uploaded files in the log folder */
        File dir = new File (dirPath);

        if (dir.exists())
        {
			/* delete any files in the log directory */
            File[] files = dir.listFiles();
            for (File file : files)
            {
                // Delete each file
                if (!file.delete())
                {
                    // Failed to delete file
                    Log.e("DD", "Failed to delete: "+file);
                }
            }
        }
    }


}
