package com.aquatriage.module1_reporting;

import android.content.Context;

import com.aquatriage.R;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import java.util.concurrent.TimeUnit;

import okhttp3.OkHttpClient;
import okhttp3.RequestBody;
import okhttp3.MultipartBody;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;
import retrofit2.http.Multipart;
import retrofit2.http.Part;
import retrofit2.http.POST;
import retrofit2.Call;

public interface AiApiService {
    @Multipart
    @POST("v1/report/triage")
    Call<AiDetectionResult> triage(
            @Part MultipartBody.Part doorSign,
            @Part MultipartBody.Part faultVideo,
            @Part("latitude") RequestBody latitude,
            @Part("longitude") RequestBody longitude
    );

    static AiApiService create(Context context) {
        String baseUrl = context.getString(R.string.ai_proxy_base_url);
        Gson gson = new GsonBuilder().create();
        OkHttpClient client = new OkHttpClient.Builder()
                // Render free tier sleeps: cold start alone can take ~50s.
                .callTimeout(60, TimeUnit.SECONDS)
                .connectTimeout(60, TimeUnit.SECONDS)
                .readTimeout(60, TimeUnit.SECONDS)
                .writeTimeout(60, TimeUnit.SECONDS)
                .addInterceptor(chain -> {
                    okhttp3.Request request = chain.request();
                    okhttp3.Response response = chain.proceed(request);
                    String rawBody;
                    try {
                        // peekBody buffers a copy and leaves Retrofit's converter body untouched.
                        rawBody = response.peekBody(2L * 1024L * 1024L).string();
                    } catch (java.io.IOException error) {
                        rawBody = "<could not read raw response body: " + error.getMessage() + ">";
                    }
                    android.util.Log.i("AI_DEBUG", "HTTP " + response.code() + " "
                            + request.url() + " rawBody=" + rawBody);
                    return response;
                })
                .build();
        return new Retrofit.Builder()
                .baseUrl(baseUrl)
                .client(client)
                .addConverterFactory(GsonConverterFactory.create(gson))
                .build()
                .create(AiApiService.class);
    }
}
