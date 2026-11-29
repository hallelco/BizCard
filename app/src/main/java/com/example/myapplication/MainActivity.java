package com.example.myapplication;
import android.view.Menu;
import android.view.MenuItem;
import android.widget.Toast;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.annotation.NonNull;
import com.google.android.gms.tasks.OnFailureListener;
import com.google.android.gms.tasks.OnSuccessListener;
import com.google.firebase.database.DatabaseReference;
import android.Manifest;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.widget.Toast;
import androidx.core.app.ActivityCompat;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.ContextCompat;


public class MainActivity extends AppCompatActivity {
    private TextView cardText;
    private String editKey = null;
    private EditText etname, etrole, etphone, etwebsite;
    private Button createButton, odotButton;
    public static final String KEY_NAME = "name";
    public static final String KEY_ROLE = "role";
    public static final String KEY_PHONE = "phone";
    public static final String KEY_WEBSITE = "website";
    public  static final String CHANNEL_ID   = "cards_channel";   // מזהה הערוץ. פנימי, המשתמש לא רואה אותו
    private static final int    NOTIF_ID     = 201;               // מזהה ההתראה. אותו מספר = אותה התראה
    private static final int    PERM_REQUEST = 1001;              // מזהה בקשת ההרשאה


    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);

        setTitle(R.string.main_screen);
        etname = findViewById(R.id.etname);
        etrole = findViewById(R.id.etrole);
        etphone = findViewById(R.id.etphone);
        etwebsite = findViewById(R.id.etwebsite);
        createButton = findViewById(R.id.createButton);

        // בדיקה אם הטופס נפתח במצב עריכה
        editKey = getIntent().getStringExtra("key");

        if (editKey != null) {
            etname.setText(getIntent().getStringExtra(KEY_NAME));
            etrole.setText(getIntent().getStringExtra(KEY_ROLE));
            etphone.setText(getIntent().getStringExtra(KEY_PHONE));
            etwebsite.setText(getIntent().getStringExtra(KEY_WEBSITE));

            createButton.setText("שמור שינויים");
            Toast.makeText(this, "עריכת כרטיס", Toast.LENGTH_SHORT).show();
        }

        createButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                saveCard();          // כל העבודה עברה למתודה אחת
            }
        });

        // שתי שורות חדשות, בסוף המתודה
        createNotificationChannel();     // שלב 1: הערוץ נוצר
        askNotificationPermission();     // שלב 2: הדיאלוג קופץ
    }

    private void saveCard() {

        Intent intent = new Intent(this,CardsListActivity.class);
        String name  = etname.getText().toString().trim();
        String role   = etrole.getText().toString().trim();
        String phone = etphone.getText().toString().trim();
        String site  = etwebsite.getText().toString().trim();

        if (name.isEmpty()) {
            Toast.makeText(this, "חובה למלא שם", Toast.LENGTH_SHORT).show();
            return;
        }

        if (role.isEmpty()) {
            Toast.makeText(this, "חובה למלא תפקיד", Toast.LENGTH_SHORT).show();
            return;
        }

        if (phone.isEmpty()) {
            Toast.makeText(this, "חובה למלא מספר טלפון", Toast.LENGTH_SHORT).show();
            return;
        }
        if(phone.length() <9){
            Toast.makeText(this,"חובה להזין מספר טלפון באורך מלא וחוקי" , Toast.LENGTH_SHORT).show();
        }

        if (site.isEmpty()) {
            Toast.makeText(this, "חובה למלא אתר אינטרנט", Toast.LENGTH_SHORT).show();
            return;
        }

        if (!FirebaseConfig.isConfigured()) {
            Toast.makeText(this, "חסרים ערכים ב-FirebaseConfig.java", Toast.LENGTH_LONG).show();
            return;
        }

        final Card card = new Card(name, role, phone, site);
        DatabaseReference ref = CardsDb.cards(this);
        if (editKey == null) {

            String key = ref.push().getKey();

            if (key == null) {
                Toast.makeText(this, "שגיאה ביצירת מפתח", Toast.LENGTH_SHORT).show();
                return;
            }
            card.setKey(key);
            ref.child(key).setValue(card)
                    .addOnSuccessListener(new OnSuccessListener<Void>() {
                @Override
                public void onSuccess(Void unused) {

                    Toast.makeText(MainActivity.this, "נשמר בענן", Toast.LENGTH_SHORT).show();
                    clearForm();
                    notifyCardSaved(card);
                    openCard(card);
                }
                     })
                    .addOnFailureListener(new OnFailureListener() {
                @Override
                public void onFailure(@NonNull Exception e) {

                    Toast.makeText(MainActivity.this, "השמירה נכשלה: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                }
            });
        }
        else {
            card.setKey(editKey);
            ref.child(editKey).setValue(card)
                    .addOnSuccessListener(new OnSuccessListener<Void>() {
                        @Override
                        public void onSuccess(Void unused) {
                            Toast.makeText(MainActivity.this, "הכרטיס עודכן", Toast.LENGTH_SHORT).show();
                            startActivity(intent);
                        }
                    })
                    .addOnFailureListener(new OnFailureListener() {
                        @Override
                        public void onFailure(@NonNull Exception e) {
                            Toast.makeText(MainActivity.this, "העדכון נכשל: " + e.getMessage(), Toast.LENGTH_LONG).show();
                        }
                    });
        }
    }

    private void openCard(Card card) {
        Intent intent = new Intent(this, CardActivity.class);
        intent.putExtra("key", card.getKey());
        intent.putExtra(KEY_NAME, card.getName());
        intent.putExtra(KEY_ROLE, card.getRole());
        intent.putExtra(KEY_PHONE, card.getPhone());
        intent.putExtra(KEY_WEBSITE, card.getSite());

        startActivity(intent);
    }

    // שלב 1: יוצרת את ערוץ ההתראות. קוראים לה פעם אחת, בפתיחת האפליקציה
    private void createNotificationChannel() {
        // ערוצים קיימים רק מאנדרואיד 8. במכשיר ישן יותר אין מה ליצור
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
           NotificationChannel channel = new NotificationChannel(CHANNEL_ID,"כרטיסים חדשים", NotificationManager.IMPORTANCE_DEFAULT);
            getSystemService(NotificationManager.class).createNotificationChannel(channel);
        }
    }

    // שלב 2: מבקשת מהמשתמש רשות להציג התראות. קוראים לה בפתיחת האפליקציה
    private void askNotificationPermission() {
        // ההרשאה קיימת רק מאנדרואיד 13. במכשיר ישן יותר אין מה לבקש
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {

           int num = ContextCompat.checkSelfPermission(this,Manifest.permission.POST_NOTIFICATIONS);
           if(num != PackageManager.PERMISSION_GRANTED){
                ActivityCompat.requestPermissions(this,new String[]{Manifest.permission.POST_NOTIFICATIONS},PERM_REQUEST);
           }

        }
    }

    // שלב 3: שולחת התראה על כרטיס שנשמר זה עתה בענן
    private void notifyCardSaved(Card card) {
        // לאן מגיעים כשלוחצים על ההתראה: מסך הכרטיס
        Intent intent = new Intent(this, CardActivity.class);
        intent.putExtra("key", card.getKey());
        intent.putExtra(KEY_NAME, card.getName());
        intent.putExtra(KEY_ROLE, card.getRole());
        intent.putExtra(KEY_PHONE, card.getPhone());
        intent.putExtra(KEY_WEBSITE, card.getSite());

        // מסך הכרטיס ייפתח לבדו, בלי מסכים ישנים מתחתיו
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);

       PendingIntent pi = PendingIntent.getActivity(this,0,intent,PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        NotificationCompat.Builder builder =
                new NotificationCompat.Builder(this, CHANNEL_ID)

                        .setSmallIcon(android.R.drawable.ic_dialog_email)
                        .setContentTitle("הכרטיס נשמר בענן")
                        .setContentText("הכרטיס של " + card.getName())
                        .setContentIntent(pi)
                        .setAutoCancel(true);       // ההתראה נעלמת אחרי שלוחצים עליה

        // בלי הרשאה ההתראה לא תוצג, ובלי שום שגיאה. לכן בודקים ומודיעים בעצמנו
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            Toast.makeText(this, "אין הרשאה להצגת התראות", Toast.LENGTH_LONG).show();
            return;
        }
        NotificationManagerCompat nm = NotificationManagerCompat.from(this);
        nm.notify(NOTIF_ID, builder.build());
    }

    // מרוקן את ארבעת השדות, כדי שאפשר יהיה להקליד מיד כרטיס חדש
    private void clearForm() {
        etname.setText("");
        etrole.setText("");
        etphone.setText("");
        etwebsite.setText("");
        etname.requestFocus();
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.main_menu, menu);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        if (item.getItemId() == R.id.action_clear) {
            if(etname.getText().toString().trim().isEmpty() &&
                    etrole.getText().toString().trim().isEmpty() &&
                    etphone.getText().toString().trim().isEmpty() &&
                    etwebsite.getText().toString().trim().isEmpty()){
                Toast.makeText(this, "הטופס כבק ריק", Toast.LENGTH_SHORT).show();
            }
            else{
                etname.setText("");
                etrole.setText("");
                etphone.setText("");
                etwebsite.setText("");
                Toast.makeText(this, "הטופס נוקה", Toast.LENGTH_SHORT).show();
                return true;
            }

        }
        else if (item.getItemId() == R.id.action_fill){
            etname.setText("שחר אבני");
            etrole.setText("סופרת");
            etphone.setText("0525381648");
            etwebsite.setText("ort.org.il");
            Toast.makeText(this, "מוצגת דוגמא", Toast.LENGTH_SHORT).show();
            return true;
        }

        else if (item.getItemId() == R.id.action_about) {
            startActivity(new Intent(this, AboutActivity.class));
            return true;
        }
        if (item.getItemId() == R.id.action_list) {
            startActivity(new Intent(this, CardsListActivity.class));
            return true;
        }
        return super.onOptionsItemSelected(item);
    }


}