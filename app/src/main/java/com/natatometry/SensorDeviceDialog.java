package com.natatometry;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.graphics.Typeface;
import android.text.InputType;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

/**
 * The dialog "Sensor Devices" of the video device: one line per device of {@link SensorDeviceList}
 * (name, Bluetooth address), the last connected device first and in bold.
 * Tap: connect at once. Long press: delete after a Yes/No question (not for the devices fixed
 * in the code). Last line "New address...": a name field and an address field on one line.
 */
public class SensorDeviceDialog {

    public interface Listener {
        /** The user chose this Bluetooth address; connect to it. */
        void onConnect(String address);
    }

    private final Activity mActivity;
    private final SensorDeviceList mList;
    private final Listener mListener;
    private final SensorDeviceList.Device mNewAddressRow =
            new SensorDeviceList.Device("New address…", "", false);
    private final List<SensorDeviceList.Device> mRows = new ArrayList<>();
    private ArrayAdapter<SensorDeviceList.Device> mAdapter;
    private AlertDialog mDialog;

    public static void show(Activity activity, SensorDeviceList list, Listener listener) {
        new SensorDeviceDialog(activity, list, listener).showList();
    }

    private SensorDeviceDialog(Activity activity, SensorDeviceList list, Listener listener) {
        mActivity = activity;
        mList = list;
        mListener = listener;
    }

    private void loadRows() {
        mRows.clear();
        mRows.addAll(mList.devices());
        mRows.add(mNewAddressRow);
    }

    private void showList() {
        AlertDialog.Builder builder = new AlertDialog.Builder(mActivity);
        Context context = builder.getContext();
        loadRows();
        mAdapter = new ArrayAdapter<SensorDeviceList.Device>(context,
                android.R.layout.simple_list_item_2, android.R.id.text1, mRows) {
            @Override
            public View getView(int position, View convertView, ViewGroup parent) {
                View row = super.getView(position, convertView, parent);
                SensorDeviceList.Device d = mRows.get(position);
                boolean last = d != mNewAddressRow && d.address.equals(mList.lastConnected());
                TextView name = (TextView) row.findViewById(android.R.id.text1);
                TextView address = (TextView) row.findViewById(android.R.id.text2);
                name.setText(d.name);
                name.setTypeface(null, last ? Typeface.BOLD : Typeface.NORMAL);
                address.setText(last ? d.address + "   (last connected)" : d.address);
                return row;
            }
        };
        ListView listView = new ListView(context);
        listView.setAdapter(mAdapter);
        listView.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                SensorDeviceList.Device d = mRows.get(position);
                mDialog.dismiss();
                if (d == mNewAddressRow) {
                    showNewAddress("", "");
                } else {
                    mListener.onConnect(d.address);
                }
            }
        });
        listView.setOnItemLongClickListener(new AdapterView.OnItemLongClickListener() {
            @Override
            public boolean onItemLongClick(AdapterView<?> parent, View view, int position, long id) {
                SensorDeviceList.Device d = mRows.get(position);
                if (d == mNewAddressRow) return true;
                if (d.fixed) {
                    Toast.makeText(mActivity, d.name + " is fixed in the code and cannot be deleted",
                            Toast.LENGTH_LONG).show();
                } else {
                    askDelete(d);
                }
                return true;
            }
        });
        builder.setTitle("Sensor Devices");
        builder.setView(listView);
        builder.setNegativeButton("CANCEL", null);
        mDialog = builder.show();
    }

    private void askDelete(final SensorDeviceList.Device d) {
        new AlertDialog.Builder(mActivity)
                .setTitle("Delete from the list?")
                .setMessage(d.name + "\n" + d.address)
                .setPositiveButton("YES", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        mList.delete(d.address);
                        loadRows();
                        mAdapter.notifyDataSetChanged();
                    }
                })
                .setNegativeButton("NO", null)
                .show();
    }

    /** Name field and address field on one line. The device enters the list after it has connected. */
    private void showNewAddress(String name, String address) {
        AlertDialog.Builder builder = new AlertDialog.Builder(mActivity);
        Context context = builder.getContext();
        final EditText nameField = new EditText(context);
        nameField.setHint("Name");
        nameField.setSingleLine(true);
        nameField.setText(name);
        final EditText addressField = new EditText(context);
        addressField.setHint("00:00:00:00:00:00");
        addressField.setSingleLine(true);
        addressField.setInputType(InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        addressField.setText(address);
        LinearLayout line = new LinearLayout(context);
        line.setOrientation(LinearLayout.HORIZONTAL);
        line.setPadding(40, 0, 40, 0);
        line.addView(nameField, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        line.addView(addressField, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.3f));

        builder.setTitle("New sensor device");
        builder.setView(line);
        builder.setPositiveButton("OK", new DialogInterface.OnClickListener() {
            @Override
            public void onClick(DialogInterface dialog, int which) {
                String typedName = nameField.getText().toString().trim();
                String typedAddress = SensorDeviceList.normalize(addressField.getText().toString());
                if (!SensorDeviceList.isValid(typedAddress)) {
                    Toast.makeText(mActivity, "Not a Bluetooth address: " + typedAddress,
                            Toast.LENGTH_LONG).show();
                    showNewAddress(typedName, typedAddress);
                    return;
                }
                mList.setPendingName(typedAddress, typedName);
                mListener.onConnect(typedAddress);
            }
        });
        builder.setNegativeButton("CANCEL", null);
        builder.show();
    }
}
