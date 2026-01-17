package com.example.qrcodeapi;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.camera.core.CameraSelector;
import androidx.camera.core.ImageAnalysis;
import androidx.camera.core.ImageProxy;
import androidx.camera.core.Preview;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.camera.view.PreviewView;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.google.common.util.concurrent.ListenableFuture;
import com.google.mlkit.vision.barcode.BarcodeScanner;
import com.google.mlkit.vision.barcode.BarcodeScanning;
import com.google.mlkit.vision.barcode.common.Barcode;
import com.google.mlkit.vision.common.InputImage;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import androidx.annotation.OptIn;
import androidx.camera.core.ExperimentalGetImage;


public class MainActivity extends AppCompatActivity {

    private static final int CAMERA_PERMISSION_REQUEST = 100;

    private PreviewView previewView;
    private TextView txtResult;
    private Button btnOpen;
    private String qrContent = "";

    // Tối ưu 1: Khai báo scanner và executor dùng chung
    private BarcodeScanner scanner;
    private ExecutorService cameraExecutor;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        previewView = findViewById(R.id.previewView);
        txtResult = findViewById(R.id.txtResult);
        btnOpen = findViewById(R.id.btnOpen);

        // Khởi tạo scanner một lần duy nhất
        scanner = BarcodeScanning.getClient();
        cameraExecutor = Executors.newSingleThreadExecutor();

        btnOpen.setEnabled(false);

        btnOpen.setOnClickListener(v -> {
            if (qrContent != null && !qrContent.isEmpty()) {
                if (qrContent.startsWith("http")) {
                    Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(qrContent));
                    startActivity(intent);
                } else {
                    Toast.makeText(this, "Nội dung không phải là liên kết!", Toast.LENGTH_SHORT).show();
                }
            }
        });

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
                == PackageManager.PERMISSION_GRANTED) {
            startCamera();
        } else {
            ActivityCompat.requestPermissions(
                    this,
                    new String[]{Manifest.permission.CAMERA},
                    CAMERA_PERMISSION_REQUEST
            );
        }
    }

    private void startCamera() {
        ListenableFuture<ProcessCameraProvider> cameraProviderFuture =
                ProcessCameraProvider.getInstance(this);

        cameraProviderFuture.addListener(() -> {
            try {
                ProcessCameraProvider cameraProvider = cameraProviderFuture.get();

                Preview preview = new Preview.Builder().build();
                preview.setSurfaceProvider(previewView.getSurfaceProvider());

                ImageAnalysis imageAnalysis =
                        new ImageAnalysis.Builder()
                                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                                .build();

                // Tối ưu 2: Sử dụng executor đã khai báo
                imageAnalysis.setAnalyzer(cameraExecutor, this::scanQRCode);

                CameraSelector cameraSelector =
                        new CameraSelector.Builder()
                                .requireLensFacing(CameraSelector.LENS_FACING_BACK)
                                .build();

                cameraProvider.unbindAll();
                cameraProvider.bindToLifecycle(
                        this, cameraSelector, preview, imageAnalysis);

            } catch (Exception e) {
                e.printStackTrace();
            }
        }, ContextCompat.getMainExecutor(this));
    }

//    @androidx.camera.core.ExperimentalGetImage
//    private void scanQRCode(ImageProxy imageProxy) {
//        if (imageProxy.getImage() == null) {
//            imageProxy.close();
//            return;
//        }
//
//        InputImage image = InputImage.fromMediaImage(
//                imageProxy.getImage(),
//                imageProxy.getImageInfo().getRotationDegrees()
//        );
//
//        // Tối ưu 3: Sử dụng scanner đã khởi tạo ở onCreate
//        scanner.process(image)
//                .addOnSuccessListener(barcodes -> {
//                    for (Barcode barcode : barcodes) {
//                        qrContent = barcode.getRawValue();
//
//                        // Tối ưu 4: Đảm bảo cập nhật UI trên Main Thread
//                        runOnUiThread(() -> {
//                            txtResult.setText(qrContent);
//                            btnOpen.setEnabled(true);
//                        });
//                    }
//                })
//                .addOnCompleteListener(task -> imageProxy.close());
//    }
@OptIn(markerClass = ExperimentalGetImage.class)
private void scanQRCode(ImageProxy imageProxy) {
    if (imageProxy.getImage() == null) {
        imageProxy.close();
        return;
    }

    InputImage image = InputImage.fromMediaImage(
            imageProxy.getImage(),
            imageProxy.getImageInfo().getRotationDegrees()
    );

    scanner.process(image)
            .addOnSuccessListener(barcodes -> {
                for (Barcode barcode : barcodes) {
                    qrContent = barcode.getRawValue();
                    runOnUiThread(() -> {
                        txtResult.setText(qrContent);
                        btnOpen.setEnabled(true);
                    });
                }
            })
            .addOnCompleteListener(task -> imageProxy.close());
}


    @Override
    protected void onDestroy() {
        super.onDestroy();
        // Giải phóng tài nguyên
        cameraExecutor.shutdown();
        scanner.close();
    }

    @Override
    public void onRequestPermissionsResult(
            int requestCode,
            @NonNull String[] permissions,
            @NonNull int[] grantResults) {

        super.onRequestPermissionsResult(requestCode, permissions, grantResults);

        if (requestCode == CAMERA_PERMISSION_REQUEST
                && grantResults.length > 0
                && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            startCamera();
        } else {
            Toast.makeText(this, "Cần quyền Camera để quét mã!", Toast.LENGTH_SHORT).show();
        }
    }
}