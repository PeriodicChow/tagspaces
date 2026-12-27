package org.tagspaces.plugins;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import androidx.core.content.FileProvider;

import java.io.File;

import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;

@CapacitorPlugin(name = "IntentHandler")
public class IntentHandlerPlugin extends Plugin {

    @PluginMethod
    public void editLocalFile(PluginCall call) {
        Uri source = Uri.parse(call.getString("uri", ""));
        if (!"file".equals(source.getScheme()) || source.getPath() == null) {
            call.reject("Expected a local file URI");
            return;
        }
        try {
            File file = new File(source.getPath()).getCanonicalFile();
            if (!file.isFile() || !file.canWrite()) {
                call.reject("File is not writable");
                return;
            }
            Uri uri = FileProvider.getUriForFile(getContext(),
                getContext().getPackageName() + ".fileprovider", file);
            Intent intent = new Intent(Intent.ACTION_EDIT)
                .setDataAndType(uri, call.getString("contentType", "application/octet-stream"))
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
            try {
                getActivity().startActivity(intent);
            } catch (ActivityNotFoundException noEditor) {
                // Some editors register only VIEW and enable saving based on the URI grant.
                getActivity().startActivity(intent.setAction(Intent.ACTION_VIEW));
            }
            call.resolve();
        } catch (Exception e) {
            call.reject("Could not open the file for editing", e);
        }
    }

    @PluginMethod
    public void getIntent(PluginCall call) {
        Intent intent = getActivity().getIntent();
        JSObject result = new JSObject();

        if (intent != null) {
            String action = intent.getAction();
            String type = intent.getType();
            Uri data = intent.getData();

            result.put("action", action != null ? action : "");
            result.put("type", type != null ? type : "");
            result.put("data", data != null ? data.toString() : "");

            // Handle content:// URIs by converting to file path if possible
            if (data != null && "content".equals(data.getScheme())) {
                // For content URIs, pass the URI string — the web layer can handle it
                result.put("uri", data.toString());
            }
        }

        call.resolve(result);
    }

    @Override
    protected void handleOnNewIntent(Intent intent) {
        super.handleOnNewIntent(intent);

        if (intent != null) {
            String action = intent.getAction();
            Uri data = intent.getData();

            if (Intent.ACTION_VIEW.equals(action) && data != null) {
                JSObject eventData = new JSObject();
                eventData.put("action", action);
                eventData.put("type", intent.getType() != null ? intent.getType() : "");
                eventData.put("data", data.toString());
                notifyListeners("onIntent", eventData, true);
            }
        }
    }
}
