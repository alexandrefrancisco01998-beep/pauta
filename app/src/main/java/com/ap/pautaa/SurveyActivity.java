package com.ap.pautaa;

import com.ap.pautaa.configuracoes.BaseActivity;
import android.app.Dialog;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.view.Window;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatDelegate;

import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;

import java.util.HashMap;
import java.util.Map;

public class SurveyActivity extends BaseActivity {

    private static final String TAG = "SurveyActivity";

    // Constantes para as etapas do survey
    private static final int STEP_SATISFACTION = 1;
    private static final int STEP_IMPROVEMENT = 2;
    private static final int STEP_NPS = 3;

    // Views
    private TextView tvQuestion;
    private TextView tvInstruction;
    private TextView tvFeedback;
    private LinearLayout layoutRating15;
    private LinearLayout layoutRating010;
    private EditText etComments;
    private Button btnContinue;
    private ImageButton btnBack;
    private ImageButton btnClose;

    // Botões de avaliação 1-5
    private Button[] ratingButtons = new Button[5];

    // Botões NPS 0-10
    private Button[] npsButtons = new Button[11];

    // Estado atual
    private int currentStep = STEP_SATISFACTION;
    private int selectedRating = -1;
    private int selectedNPS = -1;
    private String improvementComments = "";

    // Firebase
    private DatabaseReference mDatabase;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        AppCompatDelegate.setDefaultNightMode(
                AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
        );
        setContentView(R.layout.survey);

        // Inicializar Firebase
        mDatabase = FirebaseDatabase.getInstance().getReference();

        initViews();
        setupClickListeners();
        showStep(STEP_SATISFACTION);
    }

    private void initViews() {
        tvQuestion = findViewById(R.id.tv_question);
        tvInstruction = findViewById(R.id.tv_instruction);
        tvFeedback = findViewById(R.id.tv_feedback);
        layoutRating15 = findViewById(R.id.layout_rating_1_5);
        layoutRating010 = findViewById(R.id.layout_rating_0_10);
        etComments = findViewById(R.id.et_comments);
        btnContinue = findViewById(R.id.btn_continue);
        btnBack = findViewById(R.id.btn_back);
        btnClose = findViewById(R.id.btn_close);

        // Inicializar botões de avaliação 1-5
        ratingButtons[0] = findViewById(R.id.btn_rating_1);
        ratingButtons[1] = findViewById(R.id.btn_rating_2);
        ratingButtons[2] = findViewById(R.id.btn_rating_3);
        ratingButtons[3] = findViewById(R.id.btn_rating_4);
        ratingButtons[4] = findViewById(R.id.btn_rating_5);

        // Inicializar botões NPS 0-10
        npsButtons[0] = findViewById(R.id.btn_nps_0);
        npsButtons[1] = findViewById(R.id.btn_nps_1);
        npsButtons[2] = findViewById(R.id.btn_nps_2);
        npsButtons[3] = findViewById(R.id.btn_nps_3);
        npsButtons[4] = findViewById(R.id.btn_nps_4);
        npsButtons[5] = findViewById(R.id.btn_nps_5);
        npsButtons[6] = findViewById(R.id.btn_nps_6);
        npsButtons[7] = findViewById(R.id.btn_nps_7);
        npsButtons[8] = findViewById(R.id.btn_nps_8);
        npsButtons[9] = findViewById(R.id.btn_nps_9);
        npsButtons[10] = findViewById(R.id.btn_nps_10);
    }

    private void setupClickListeners() {
        // Botões de navegação
        btnClose.setOnClickListener(v -> finish());
        btnBack.setOnClickListener(v -> goToPreviousStep());
        btnContinue.setOnClickListener(v -> goToNextStep());

        // Botões de avaliação 1-5
        for (int i = 0; i < ratingButtons.length; i++) {
            final int rating = i + 1;
            ratingButtons[i].setOnClickListener(v -> selectRating(rating));
        }

        // Botões NPS 0-10
        for (int i = 0; i < npsButtons.length; i++) {
            final int nps = i;
            npsButtons[i].setOnClickListener(v -> selectNPS(nps));
        }
    }

    private void selectRating(int rating) {
        selectedRating = rating;

        // Resetar todos os botões
        for (Button btn : ratingButtons) {
            btn.setSelected(false);
            btn.setBackgroundResource(R.drawable.rating_button_unselected);
        }

        // Marcar o selecionado
        ratingButtons[rating - 1].setSelected(true);

        // Definir cor baseada na avaliação
        if (rating <= 2) {
            ratingButtons[rating - 1].setBackgroundResource(R.drawable.rating_button_negative);
            showFeedback(getString(R.string.unsatisfied), R.color.color_error);
        } else if (rating == 3) {
            ratingButtons[rating - 1].setBackgroundResource(R.drawable.rating_button_neutral);
            showFeedback(getString(R.string.normal), R.color.color_primary);
        } else {
            ratingButtons[rating - 1].setBackgroundResource(R.drawable.rating_button_positive);
            showFeedback(getString(R.string.very_satisfied), R.color.color_primary);
        }

        btnContinue.setEnabled(true);
    }

    private void selectNPS(int nps) {
        selectedNPS = nps;

        // Resetar todos os botões
        for (Button btn : npsButtons) {
            btn.setSelected(false);
            btn.setBackgroundResource(R.drawable.nps_button_unselected);
        }

        // Marcar o selecionado
        npsButtons[nps].setSelected(true);

        // Definir cor e feedback baseado no NPS
        if (nps <= 6) {
            npsButtons[nps].setBackgroundResource(R.drawable.rating_button_negative);
            showFeedback(getString(R.string.will_not_recommend), R.color.color_error);
        } else if (nps <= 8) {
            npsButtons[nps].setBackgroundResource(R.drawable.rating_button_neutral);
            showFeedback(getString(R.string.can_recommend), R.color.color_error);
        } else {
            npsButtons[nps].setBackgroundResource(R.drawable.rating_button_positive);
            showFeedback(getString(R.string.totally_recommend), R.color.color_accent);
        }

        btnContinue.setEnabled(true);
    }

    private void showFeedback(String text, int colorRes) {
        tvFeedback.setText(text);
        tvFeedback.setTextColor(getResources().getColor(colorRes));
        tvFeedback.setVisibility(View.VISIBLE);
    }

    private void showStep(int step) {
        currentStep = step;

        // Resetar visibilidade
        layoutRating15.setVisibility(View.GONE);
        layoutRating010.setVisibility(View.GONE);
        etComments.setVisibility(View.GONE);
        tvFeedback.setVisibility(View.GONE);
        btnContinue.setEnabled(false);

        switch (step) {
            case STEP_SATISFACTION:
                tvQuestion.setText(R.string.question_satisfaction);
                tvInstruction.setText(R.string.please_choose_scale);
                layoutRating15.setVisibility(View.VISIBLE);
                btnBack.setVisibility(View.GONE);
                btnContinue.setEnabled(selectedRating != -1);
                break;

            case STEP_IMPROVEMENT:
                tvQuestion.setText(R.string.question_improvement);
                tvInstruction.setText(R.string.please_enter_reason);
                etComments.setVisibility(View.VISIBLE);
                etComments.setText(improvementComments);
                btnBack.setVisibility(View.VISIBLE);
                btnContinue.setEnabled(true); // Comentário é opcional
                break;

            case STEP_NPS:
                tvQuestion.setText(R.string.question_nps);
                tvInstruction.setText(R.string.please_choose_scale);
                layoutRating010.setVisibility(View.VISIBLE);
                btnBack.setVisibility(View.VISIBLE);
                btnContinue.setEnabled(selectedNPS != -1);
                break;
        }
    }

    private void goToPreviousStep() {
        switch (currentStep) {
            case STEP_IMPROVEMENT:
                showStep(STEP_SATISFACTION);
                break;
            case STEP_NPS:
                showStep(STEP_IMPROVEMENT);
                break;
        }
    }

    private void goToNextStep() {
        switch (currentStep) {
            case STEP_SATISFACTION:
                if (selectedRating != -1) {
                    showStep(STEP_IMPROVEMENT);
                }
                break;

            case STEP_IMPROVEMENT:
                improvementComments = etComments.getText().toString();
                showStep(STEP_NPS);
                break;

            case STEP_NPS:
                if (selectedNPS != -1) {
                    completeSurvey();
                }
                break;
        }
    }

    private void showSurveyThankYouDialog() {
        // Salvar dados do survey
        saveSurveyData();

        // Mostrar mensagem de sucesso
        Toast.makeText(this, R.string.survey_completed, Toast.LENGTH_LONG).show();

        // Fechar activity
        setResult(RESULT_OK);
        finish();
    }

    private void completeSurvey() {
        // Criar o diálogo customizado
        Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setContentView(R.layout.obrigado);
        dialog.setCancelable(false); // Não permite fechar tocando fora

        // Configurar transparência do fundo
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawableResource(R.color.color_transparent);
        }

        Button btnNow = dialog.findViewById(R.id.btn_now);

        // Ação do botão Agora
        btnNow.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
                showSurveyThankYouDialog();
            }
        });

        // Mostrar o diálogo
        dialog.show();
    }

    private void saveSurveyData() {
        // Gerar ID único para a avaliação
        String surveyId = mDatabase.child("avaliacoes").push().getKey();

        if (surveyId == null) {
            Log.e(TAG, "Erro ao gerar ID da avaliação");
            Toast.makeText(this, getString(R.string.erro_ao_salvar_avaliacao), Toast.LENGTH_SHORT).show();
            return;
        }

        // Criar objeto com os dados da avaliação
        Map<String, Object> surveyData = new HashMap<>();
        surveyData.put("satisfactionRating", selectedRating);
        surveyData.put("improvementComments", improvementComments);
        surveyData.put("npsScore", selectedNPS);
        surveyData.put("timestamp", System.currentTimeMillis());

        // Classificar NPS
        String npsCategory;
        if (selectedNPS <= 6) {
            npsCategory = "Detrator";
        } else if (selectedNPS <= 8) {
            npsCategory = "Neutro";
        } else {
            npsCategory = "Promotor";
        }
        surveyData.put("npsCategory", npsCategory);

        // Classificar satisfação
        String satisfactionCategory;
        if (selectedRating <= 2) {
            satisfactionCategory = "Insatisfeito";
        } else if (selectedRating == 3) {
            satisfactionCategory = "Neutro";
        } else {
            satisfactionCategory = "Satisfeito";
        }
        surveyData.put("satisfactionCategory", satisfactionCategory);

        // Salvar no Firebase
        mDatabase.child("avaliacoes").child(surveyId).setValue(surveyData)
                .addOnSuccessListener(aVoid -> {
                    Log.d(TAG, "Avaliação salva com sucesso: " + surveyId);
                    // Dados salvos com sucesso - não precisa fazer nada aqui
                    // pois a interface já foi atualizada
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Erro ao salvar avaliação", e);
                    Toast.makeText(SurveyActivity.this,
                            "Erro ao salvar avaliação. Tente novamente.",
                            Toast.LENGTH_SHORT).show();
                });

        // Log local para debug
        Log.d(TAG, "Dados da avaliação:");
        Log.d(TAG, "ID: " + surveyId);
        Log.d(TAG, "Satisfação: " + selectedRating + " (" + satisfactionCategory + ")");
        Log.d(TAG, "Comentários: " + improvementComments);
        Log.d(TAG, "NPS: " + selectedNPS + " (" + npsCategory + ")");
    }
}