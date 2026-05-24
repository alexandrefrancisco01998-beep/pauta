package com.ap.pautaa;

import com.ap.pautaa.configuracoes.BaseActivity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;
import android.widget.ImageButton;
import android.widget.Toast;
import androidx.cardview.widget.CardView;

public class Contactos extends BaseActivity {

    private ImageButton btnPhone, btnEmail, btnWhatsApp, btnLinkedIn, btnWebsite;
    private CardView cardEmergency, cardSupport, cardSales;

    // Informações de contato
    private final String PHONE_NUMBER = "+258849431020";
    private final String EMAIL_ADDRESS = "alexandrefrancisco01998@gmail.com";
    private final String WHATSAPP_NUMBER = "+258849431020";
    private final String LINKEDIN_URL = "https://linkedin.com/in/seuperfil";
    private final String WEBSITE_URL = "https://politicasdeuso.web.app";

    // Contatos específicos por departamento
    private final String EMERGENCY_PHONE = "+258849431020";
    private final String SUPPORT_EMAIL = "alexandrefrancisco01998@gmail.com";
    private final String SALES_PHONE = "+258849431020";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_contactos);

        // Configurar ActionBar
        if (getSupportActionBar() != null) {
            getSupportActionBar().setTitle(getString(R.string.contatos_ajuda));
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }

        initializeViews();
        setupClickListeners();
    }

    private void initializeViews() {
        // Botões principais de contato
        btnPhone = findViewById(R.id.btn_phone);
        btnEmail = findViewById(R.id.btn_email);
        btnWhatsApp = findViewById(R.id.btn_whatsapp);
        btnLinkedIn = findViewById(R.id.btn_linkedin);
        btnWebsite = findViewById(R.id.btn_website);

        // Cards de contatos específicos
        cardEmergency = findViewById(R.id.card_emergency);
        cardSupport = findViewById(R.id.card_support);
        cardSales = findViewById(R.id.card_sales);
    }

    private void setupClickListeners() {
        // Botão para fazer ligação
        btnPhone.setOnClickListener(v -> makePhoneCall(PHONE_NUMBER));

        // Botão para enviar email
        btnEmail.setOnClickListener(v -> sendEmail(EMAIL_ADDRESS, "Contato via App", ""));

        // Botão para WhatsApp
        btnWhatsApp.setOnClickListener(v -> openWhatsApp(WHATSAPP_NUMBER));

        // Botão para LinkedIn
        btnLinkedIn.setOnClickListener(v -> openLinkedIn());

        // Botão para Website
        btnWebsite.setOnClickListener(v -> openWebsite(WEBSITE_URL));

        // Cards de contatos específicos
        cardEmergency.setOnClickListener(v -> showEmergencyOptions());
        cardSupport.setOnClickListener(v -> contactSupport());
        cardSales.setOnClickListener(v -> contactSales());
    }

    private void makePhoneCall(String phoneNumber) {
        try {
            Intent callIntent = new Intent(Intent.ACTION_DIAL);
            callIntent.setData(Uri.parse("tel:" + phoneNumber));
            startActivity(callIntent);
        } catch (Exception e) {
            // Fallback: abre o discador padrão do sistema
            try {
                Intent dialIntent = new Intent(Intent.ACTION_VIEW, Uri.parse("tel:" + phoneNumber));
                startActivity(dialIntent);
            } catch (Exception e2) {
                showToast("Erro ao iniciar chamada: " + e2.getMessage());
            }
        }
    }

    private void sendEmail(String emailAddress, String subject, String body) {
        try {
            Intent emailIntent = new Intent(Intent.ACTION_SENDTO);
            emailIntent.setData(Uri.parse("mailto:" + emailAddress));
            emailIntent.putExtra(Intent.EXTRA_SUBJECT, subject);
            emailIntent.putExtra(Intent.EXTRA_TEXT, body);

            try {
                startActivity(Intent.createChooser(emailIntent, "Escolher cliente de email"));
            } catch (Exception e) {
                // Fallback: abre Gmail no navegador
                String gmailUrl = "https://mail.google.com/mail/?view=cm&fs=1&to=" + emailAddress +
                        "&su=" + Uri.encode(subject) + "&body=" + Uri.encode(body);
                openWebsite(gmailUrl);
            }
        } catch (Exception e) {
            showToast("Erro ao abrir email: " + e.getMessage());
        }
    }

    private void openWhatsApp(String phoneNumber) {
        try {
            // Remove o símbolo + do número
            String cleanNumber = phoneNumber.replace("+", "");

            // Primeiro tenta abrir o WhatsApp diretamente
            Intent whatsappIntent = new Intent(Intent.ACTION_VIEW);
            whatsappIntent.setData(Uri.parse("whatsapp://send?phone=" + cleanNumber));
            whatsappIntent.setPackage("com.whatsapp");

            try {
                startActivity(whatsappIntent);
                return;
            } catch (Exception e) {
                // Se falhar, tenta o WhatsApp Business
                whatsappIntent.setPackage("com.whatsapp.w4b");
                try {
                    startActivity(whatsappIntent);
                    return;
                } catch (Exception e2) {
                    // Se ambos falharem, abre no navegador
                    openWhatsAppInBrowser(cleanNumber);
                }
            }
        } catch (Exception e) {
            showToast("Erro ao abrir WhatsApp: " + e.getMessage());
        }
    }

    private void openWhatsAppInBrowser(String phoneNumber) {
        try {
            String url = "https://wa.me/" + phoneNumber;
            Intent browserIntent = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
            startActivity(browserIntent);
        } catch (Exception e) {
            showToast("Erro ao abrir WhatsApp no navegador: " + e.getMessage());
        }
    }

    private void openWebsite(String url) {
        try {
            Intent browserIntent = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
            startActivity(browserIntent);
        } catch (Exception e) {
            // Se não conseguir abrir, tenta com Intent genérico
            try {
                Intent genericIntent = new Intent(Intent.ACTION_VIEW);
                genericIntent.setData(Uri.parse(url));
                genericIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(genericIntent);
            } catch (Exception e2) {
                showToast("Erro ao abrir link: " + e2.getMessage());
            }
        }
    }

    private void showEmergencyOptions() {
        android.app.AlertDialog.Builder builder = new android.app.AlertDialog.Builder(this);
        builder.setTitle(getString(R.string.contato_de_emergencia))
                .setMessage(getString(R.string.ligar_para_o_numero_de_emergencia))
                .setPositiveButton("Ligar", (dialog, which) -> makePhoneCall(EMERGENCY_PHONE))
                .setNegativeButton("Cancelar", null)
                .show();
    }

    private void contactSupport() {
        android.app.AlertDialog.Builder builder = new android.app.AlertDialog.Builder(this);
        builder.setTitle(getString(R.string.suporte_tecnico))
                .setItems(new String[]{"Enviar Email", "Ligar", "WhatsApp", "Chat Online"},
                        (dialog, which) -> {
                            switch (which) {
                                case 0:
                                    sendEmail(SUPPORT_EMAIL, "Solicitação de Suporte",
                                            "Descreva aqui o seu problema:");
                                    break;
                                case 1:
                                    makePhoneCall(PHONE_NUMBER);
                                    break;
                                case 2:
                                    openWhatsApp(PHONE_NUMBER);
                                    break;
                                case 3:
                                    openWebsite(WEBSITE_URL + "/chat");
                                    break;
                            }
                        })
                .show();
    }

    private void contactSales() {
        android.app.AlertDialog.Builder builder = new android.app.AlertDialog.Builder(this);
        builder.setTitle(getString(R.string.departamento_de_vendas))
                .setMessage(getString(R.string.como_gostaria_de_entrar_em_contato))
                .setPositiveButton("Ligar", (dialog, which) -> makePhoneCall(SALES_PHONE))
                .setNegativeButton("WhatsApp", (dialog, which) -> openWhatsApp(SALES_PHONE))
                .setNeutralButton("Cancelar", null)
                .show();
    }

    // Método para abrir LinkedIn - sempre funciona
    private void openLinkedIn() {
        try {
            // Primeiro tenta abrir no app do LinkedIn
            Intent linkedinIntent = new Intent(Intent.ACTION_VIEW);
            linkedinIntent.setData(Uri.parse(LINKEDIN_URL));
            linkedinIntent.setPackage("com.linkedin.android");

            try {
                startActivity(linkedinIntent);
            } catch (Exception e) {
                // Se falhar, abre no navegador
                openWebsite(LINKEDIN_URL);
            }
        } catch (Exception e) {
            // Fallback final
            openWebsite(LINKEDIN_URL);
        }
    }

    // Método adicional para verificar se um app está instalado (caso precise usar)
    private boolean isAppInstalled(String packageName) {
        try {
            getPackageManager().getPackageInfo(packageName, PackageManager.GET_ACTIVITIES);
            return true;
        } catch (PackageManager.NameNotFoundException e) {
            return false;
        }
    }

    private void showToast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }

    @Override
    public boolean onSupportNavigateUp() {
        onBackPressed();
        return true;
    }
}