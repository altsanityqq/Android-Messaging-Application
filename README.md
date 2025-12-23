# Android Secure Messaging Application

This repository contains an Android mobile application developed as a **practical implementation of a master’s qualification thesis**.

## 📱 Screenshots
<img width="200" height="1280" alt="image" src="https://github.com/user-attachments/assets/b01f417d-d0a4-487c-94bd-e2b7b5d2abf0" />

<img width="200" height="1280" alt="image" src="https://github.com/user-attachments/assets/48f66870-6d5d-4a22-9c88-b2b7b74a5a56" />

<img width="200" height="1280" alt="image" src="https://github.com/user-attachments/assets/aee5b6ff-7fba-4b7c-bb11-eb40951d3952" />

<img width="200" height="1280" alt="image" src="https://github.com/user-attachments/assets/44db7ba8-1061-404a-a060-c3f8300495f5" />

<img width="200" height="1280" alt="image" src="https://github.com/user-attachments/assets/4011e43c-ea93-4215-918d-d5b4b455dd28" />


## 📘 Academic Context

This project was created **specifically for the master’s thesis** of:

**Oleksandr Kholdieiev**  
Master’s degree student  
Field of study: Information and Cyber Security  

**Thesis title:**  
*“Development and Implementation of a Multi-Level Security System for an Android Mobile Application”*

The application serves as an **experimental and research prototype** demonstrating modern approaches to securing Android applications, with a particular focus on secure real-time messaging and data protection.

---

## 🎯 Project Goal

The main goal of this project is to design and implement a **secure Android messaging application** that applies a **multi-layered security approach**, including:

- secure authentication,
- strict server-side access control,
- client-side cryptography,
- protection against reverse engineering,
- compliance with OWASP Mobile Security recommendations.

The project is intended for **educational and research purposes** and is not positioned as a commercial product.

---

## 🔐 Key Security Features

- **Firebase Authentication**
  - Email & password authentication
  - Email verification
  - Account-based access control

- **End-to-End Encryption (E2EE)**
  - Asymmetric key pairs generated and stored using **Android Keystore**
  - Key agreement via **ECDH**
  - Message encryption using **AES-GCM**
  - Server never has access to plaintext messages

- **Secure Key Management**
  - Private keys are non-exportable
  - Cryptographic operations are performed inside Android Keystore

- **Server-Side Security (Firebase Firestore Rules)**
  - Strict access control based on authentication state
  - Chat and message access limited to chat participants only
  - Prevention of unauthorized reads, writes, and data tampering

- **Client Code Protection**
  - Code obfuscation using **R8 / ProGuard**
  - Minimization of sensitive client-side logic
  - Protection against reverse engineering and client modification

- **Secure Network Communication**
  - TLS-protected communication
  - Encrypted payloads stored in Firestore

---

## 🛠️ Tech Stack

- **Language:** Kotlin  
- **UI:** Jetpack Compose  
- **Architecture:** MVVM  
- **Backend:** Firebase (Authentication, Firestore)  
- **Cryptography:**  
  - Android Keystore  
  - ECDH key agreement  
  - AES-GCM encryption  

---

## 🧪 Research and Testing

The application is used as a **research platform** for:

- evaluating mobile security threats,
- testing access control policies,
- validating end-to-end encryption,
- assessing compliance with **OWASP Mobile Top 10** and **MASVS** requirements.

---

## 📚 Academic Disclaimer

This project was developed **exclusively for academic purposes** as part of a master’s qualification work.  
It is intended to demonstrate security concepts, architectural decisions, and practical implementation techniques in Android application development.

---

## 📄 License

This project is provided for educational and research use.  
The author retains full authorship of the implementation.
