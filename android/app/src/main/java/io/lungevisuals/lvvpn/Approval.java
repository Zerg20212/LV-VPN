package io.lungevisuals.lvvpn;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageInstaller;
import android.os.Bundle;
import android.widget.Toast;

public class Approval extends Activity {
    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        int status=getIntent().getIntExtra(PackageInstaller.EXTRA_STATUS,PackageInstaller.STATUS_FAILURE);
        if(status==PackageInstaller.STATUS_PENDING_USER_ACTION){
            Intent prompt=getIntent().getParcelableExtra(Intent.EXTRA_INTENT);
            if(prompt!=null)startActivity(prompt);
        }else Toast.makeText(this,status==PackageInstaller.STATUS_SUCCESS?"LV VPN установлен":"Установка не завершена",Toast.LENGTH_LONG).show();
        finish();
    }
}
