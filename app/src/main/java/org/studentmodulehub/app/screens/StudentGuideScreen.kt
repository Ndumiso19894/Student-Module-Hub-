package org.studentmodulehub.app

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

private data class GuideItem(
    val title: String,
    val introduction: String,
    val beforeYouStart: String,
    val steps: List<String>,
    val importantNotes: List<String>,
    val examples: List<String> = emptyList(),
    val paymentGuide: String = "",
    val afterCompletionTitle: String = "",
    val afterCompletion: List<String> = emptyList(),
    val linkLabel: String,
    val url: String,
)

private val guideItems = listOf(
    GuideItem(
        title = "1. Apply for admission",
        introduction = "This section is for people who want to apply to study at UNISA. Applying for admission and registering are two different processes. An application asks UNISA to consider you for a qualification. Registration happens later, after you have received and accepted an offer and the relevant registration period is open.",
        beforeYouStart = "Before opening the application tool, decide which qualification you want to apply for and check that it is offered for the intake you are applying for. Have your personal details and supporting documents ready. The exact documents and application requirements depend on your qualification, previous studies and applicant category.",
        steps = listOf(
            "Open the official application tool using the button below. Check that the page is an official UNISA website and that the application period for your intended intake is open.",
            "Choose the correct application category. For example, undergraduate, honours/postgraduate diploma, or master's and doctoral applications are not necessarily handled in the same way. Do not select a category simply because it looks familiar; choose the one that matches the qualification you intend to study.",
            "Find the qualification you want. Read its admission requirements carefully, including the required prior qualification, subjects, marks, minimum admission points where applicable, professional requirements and any additional selection conditions.",
            "Check the qualification code and name. Make sure you are applying for the correct qualification and not a similarly named programme at a different level.",
            "Read the application instructions for your category before filling in the form. Make a note of the closing date, application fee rules, document requirements and any special instructions for international applicants or applicants with foreign qualifications.",
            "Enter your personal information exactly as it appears on your official identity or travel documents. Check your names, surname, date of birth, identity/passport number, cellphone number and email address before moving on.",
            "If you already have a UNISA student number, use it when the application asks for it. If you are a first-time applicant and do not yet have one, follow the tool's instructions for a new applicant. Do not invent or borrow a student number.",
            "Upload every supporting document requested by the application. Depending on your circumstances, these may include certified identity documents, school results, academic transcripts, certificates, proof of name changes, or documents relating to foreign qualifications. Follow the current instructions about certification, file type, file size and whether documents must be uploaded separately.",
            "Open each uploaded document, where the portal allows this, and check that it is the correct document, readable, complete and not cut off. A blurry photograph, missing page or incorrect file can delay the assessment of an application.",
            "Review the entire application before submitting it. Check the qualification, personal details, contact information, answers and uploaded documents. Correct errors while the form is still editable.",
            "Pay an application fee only if the current official instructions say that a fee applies to your application. Use the payment method and reference details shown by UNISA. Do not pay into a bank account supplied by an unofficial person.",
            "Submit the application and wait for the portal to confirm that it has been received. A saved draft is not necessarily a submitted application. Look for a confirmation message, application reference or status and keep a screenshot or copy for your records.",
            "Return to the official application status facility when you need to follow progress. Sign in using the details requested, check whether documents or further information are outstanding, and respond to requests before their stated deadlines.",
            "If UNISA sends an offer, read the offer carefully. Check the qualification, conditions, acceptance deadline and next steps. Accept the offer through the official process if you intend to take it up. An offer does not automatically mean that you are fully registered.",
            "After accepting an offer, follow the separate registration instructions when registration opens. Keep checking your myLife email and the official UNISA website for messages about your application."
        ),
        importantNotes = listOf(
            "Admission requirements, application periods, fees and supporting-document rules can change. The current instructions shown by UNISA for your qualification and intake take priority over general examples in this guide.",
            "Do not upload false, altered or someone else's documents. Keep copies of everything you submit and never share your password or one-time PIN.",
            "If the portal rejects a document, read the error message and correct the file or document type. If the reason is unclear, contact UNISA through its official student support channels and quote your application reference."
        ),
        examples = listOf(
            "Qualification field: select the exact qualification you intend to study. Example of the format you may see: 'Bachelor of Arts in Criminology'. This is only an illustration of a qualification name; choose the qualification and code shown in your own application and confirm that it is the one you want.",
            "Applicant category: choose the category that matches the qualification level, such as undergraduate, honours/postgraduate diploma, or master's/doctoral. Do not choose undergraduate merely because this is your first time applying to UNISA; choose according to the level of the qualification.",
            "Personal details: if the form asks for surname, enter your surname exactly as it appears on your ID or passport. If it asks for date of birth, use the date format shown on the form. If your current surname differs from your academic documents, prepare the supporting name-change document requested by UNISA.",
            "Contact details: enter a cellphone number you currently use and an email address you can access. Example format for a South African cellphone number: 082 123 4567. This is an example of formatting only; enter your own active number. Check every digit because UNISA may use these details to contact you.",
            "Previous education: enter the name of the school or institution, qualification, year completed and results exactly as requested. If you attended another university or college, declare that study and prepare the official academic record. If you have never studied at tertiary level, select the truthful 'No' or 'Not applicable' option if the form provides one.",
            "Document checklist for a typical South African undergraduate application: prepare the identity document requested by UNISA, school-leaving certificate/results, and an official academic record if you previously studied at another tertiary institution. If your names differ across documents, prepare the relevant marriage certificate, divorce decree or other official proof of the name change. The application portal's checklist determines which documents are compulsory for your case.",
            "For applicants with foreign qualifications: prepare the passport or identity document requested, foreign school or tertiary certificates and transcripts, and any translations or evaluation documents specifically required by UNISA or the relevant authority. Do not assume that a South African applicant's checklist applies to an international application.",
            "For honours or postgraduate diploma applications: prepare the completed prior qualification certificate where available and an official academic transcript showing modules, marks and the grading information requested. For master's or doctoral applications, check the qualification-specific requirements because a research proposal, CV, departmental form or other supporting document may be required.",
            "File preparation: scan each required document clearly, include every page and save it in a file format and size accepted by the portal. Example file names: ID_document.pdf, School_results.pdf, Academic_record.pdf. These are naming examples only; use your own documents and follow the portal's current file-size and format rules.",
            "Before submitting: compare your entries against your ID/passport and academic records. Confirm the qualification name and code, applicant category, contact details, education history and uploaded documents. Open each file to make sure it is readable. A student-number application or saved draft is not necessarily a completed application for admission."
        ),
        paymentGuide = "APPLICATION FEE (check the live UNISA fee page before paying): UNISA's current published undergraduate application instructions show a non-refundable online application fee of R160 for applicants who are required to pay it. The fee is generally a once-off fee for first-time applicants at UNISA; applicants who previously paid an application fee should check the official FAQ rather than paying again. UNISA instructs applicants to pay after receiving a student number. Use the application-fee allocation reference: your 8-digit student number, one space, then 5370810030. Example only: if the student number were 12345678, the reference would be '12345678 5370810030'. Do not use this example as your own student number. Pay by an official UNISA payment channel, retain the receipt and follow the current instruction to email proof of payment to susdepid@unisa.ac.za if required. The application fee is non-refundable and must be paid by the relevant application closing date. An application is not complete merely because a student number has been issued.",
        afterCompletionTitle = "What to expect after submitting your application and paying the application fee",
        afterCompletion = listOf(
            "First, keep the application submission confirmation. This is evidence that you completed the online submission step. Write down or save the application reference or student number displayed by the system. A payment receipt by itself is not proof that an application was submitted.",
            "Keep the application-fee payment receipt or EFT confirmation. Check that the payment was made using the application-fee reference specified by UNISA and that the amount and date are correct. If the portal or UNISA instructions require proof of payment to be sent or uploaded, follow that instruction and keep evidence that you did so.",
            "Allow time for the payment to be identified and allocated to your application. A payment may not appear immediately. If it does not reflect after the processing period stated by UNISA, compare the receipt with the reference you used and follow the official payment-query instructions. Do not pay a second time simply because the portal has not updated without first checking what happened to the first payment.",
            "The application then goes through an assessment process. UNISA may check your identity and supporting documents, verify your previous qualifications and results, and assess whether you meet the admission requirements and any selection conditions for the qualification.",
            "Check the application status whenever you receive an update or need to follow progress. Status descriptions can vary. Read the full message beside the status rather than relying on a colour or a short label alone.",
            "If the system says that documents are outstanding, identify exactly which document is requested. Upload the correct, complete and readable document using the instructions provided, and keep a copy of what you submitted. Do not upload unrelated documents as a substitute.",
            "If the application is still being assessed or pending, this does not automatically mean that it has been rejected. It means that a final decision may not yet be available. Continue checking for messages and allow the university's assessment process to run.",
            "If the application is successful and UNISA issues an offer, read the offer carefully. Confirm the qualification, academic year or intake, any conditions and the deadline for accepting it. Follow the acceptance instructions within the stated period if you want to take up the offer.",
            "If the application is unsuccessful, read the reason given. Check whether the decision relates to admission requirements, missing documents, qualification capacity or another condition. Follow any review or appeal process only if UNISA provides one and only within its stated deadline.",
            "If you accept an offer, prepare for the separate registration process. Admission or offer acceptance does not by itself mean that you have selected modules, paid the registration amount or become a registered student.",
            "Continue checking the contact details and email account supplied in your application. Keep the application confirmation, payment receipt, uploaded documents and UNISA messages together until the application and registration process is complete."
        ),
        linkLabel = "Open the official application tool",
        url = "https://www.unisa.ac.za/sites/corporate/default/Apply-for-admission/Apply-for-admission-to-study:-application-tool"
    ),
    GuideItem(
        title = "2. Register for your studies",
        introduction = "Registration is the process of formally enrolling for your qualification and the modules you will study in a particular semester or academic year. A student who has applied or received an offer is not automatically registered. You must complete the registration process and meet the applicable payment and academic requirements.",
        beforeYouStart = "Have your UNISA student number and login details available. Check that the correct registration period is open for your qualification level. If you are a new student, first make sure you have followed the offer-acceptance instructions. Returning students should check their academic record, outstanding fees and qualification rules before selecting modules.",
        steps = listOf(
            "Open the official registration information page using the button below. Choose the registration route that matches your qualification: undergraduate, postgraduate diploma or honours, master's, or doctoral. The process and requirements may differ by level.",
            "Read the registration dates and instructions before starting. Confirm that registration is open for the correct semester or year and that your qualification is listed for that registration period.",
            "If you are a new student, check that you have received and accepted the relevant offer and completed any required first-time registration steps. If you are a returning student, confirm that you are permitted to continue with the qualification and that you are not blocked by an unresolved administrative issue.",
            "Open the web registration facility from the official UNISA registration page. Select the correct qualification level when the system asks you to do so.",
            "Enter your student number and the other requested information. Check that the name and qualification shown on screen belong to you. If the details are wrong, do not continue using another person's information.",
            "Review your personal and contact details. Update your cellphone number, email address and physical or postal address where the system allows it. Correct contact details matter because UNISA uses them to communicate with you and may use the address for study-material delivery.",
            "Read the curriculum or qualification rules before choosing modules. Check which modules are compulsory, which are electives, and whether there is a recommended sequence. Check prerequisites and co-requisites: a prerequisite may need to be passed before a later module can be taken, while a co-requisite may need to be taken at the same time.",
            "Select only modules that belong to your qualification and that you are eligible to take. Check every module code and description. Do not choose a module just because its title sounds similar to the one you need.",
            "Choose the correct study period for every module. UNISA commonly uses 1 for first semester, 2 for second semester and 0 for a year module. Check the period shown for the specific module rather than guessing.",
            "Check the total number of modules and credits. Do not exceed the permitted credit load or the maximum time allowed to complete the qualification. A module selection that exceeds the rules may be changed or removed by the university and can delay registration.",
            "Use the official fee quotation facility to calculate the cost of the selected modules. Review the tuition amount, any applicable additional charges, outstanding balances and the minimum amount that must be paid before registration can be processed.",
            "If the fee quotation is more than you can afford, review your module choices and the registration rules before removing anything. Removing a compulsory module or choosing the wrong study period can affect your academic plan. Contact a student adviser if you are unsure.",
            "Choose an approved UNISA payment method and follow the payment instructions exactly. Check the beneficiary and payment reference before confirming a payment. Never use bank details sent to you by an unofficial person.",
            "Save your proof of payment. It may be needed if a payment does not reflect or if you need to query your student account. Allow for the payment processing time stated by UNISA.",
            "Return to the registration process and submit your registration. Do not assume that calculating fees or making a payment alone completes registration; the registration request itself must also be submitted.",
            "Wait for the system to display a submission or registration confirmation. Save or print the confirmation and note any reference number. If the system reports an error or says that action is still required, follow the message rather than assuming you are registered.",
            "Check your registration status and the list of registered modules after processing. Confirm that every intended module appears with the correct code and study period. If a module is missing or incorrect, use the official process to query or amend it within the permitted period.",
            "After registration, open myModules and check whether your module sites are available. Some sites may take time to appear after registration data is processed. Continue checking your myLife email for registration and module announcements."
        ),
        importantNotes = listOf(
            "A fee quotation is an estimate of the amount due; it is not proof that registration has been completed.",
            "Keep the registration confirmation, fee quotation and proof of payment. These records make it easier to resolve a query.",
            "If you need to add or change modules after registering, use the official amendment process and check the deadline. Do not submit a duplicate registration as a workaround."
        ),
        examples = listOf(
            "Qualification and curriculum: open the curriculum for your exact qualification and use it as the basis for choosing modules. Do not select modules only because their names sound familiar. Compare each module code and title with the curriculum and your academic record.",
            "Module selection: when the registration form displays a module code, title and study period, check all three before selecting it. Example: if the curriculum identifies a module as a second-semester module, choose the option marked '2' for that module, not '1'. UNISA's registration guidance uses 1 for semester 1, 2 for semester 2 and 0 for a year module; check the current instructions for the registration period.",
            "Prerequisite example: if a module description says that another module must first be passed, that earlier module is a prerequisite. Check your academic record to confirm that you have passed it before trying to register for the next module. A co-requisite means the specified module must be taken together with another module, where the curriculum allows this.",
            "Credits example: if the curriculum shows that a module carries a certain number of credits, those credits count towards the total required for the qualification. Add the credits shown for the modules you intend to select and compare the total with UNISA's permitted study load and your qualification rules. Do not exceed the allowed load without the required approval.",
            "Fee quotation example: suppose your own registration quotation displays total fees of R8,000 and a minimum amount payable now of R3,000. The R8,000 is the displayed total estimate and R3,000 is the displayed initial payment in this illustration only. These are not current UNISA fee rates. Use the amounts and due dates shown on your own quotation, including any existing account balance.",
            "Student details: when the form asks for your student number, enter your own UNISA student number. Check the name and contact information displayed. If the address, cellphone number or email is incorrect, follow the available update process before completing registration.",
            "Final review: before submitting, check the qualification, each module code, module title, study period, total credits, fee quotation and contact details. Remove any module you selected by mistake and make sure the modules you need are all included.",
            "After submission: save or download the registration confirmation and payment receipt. Then check your registration record to confirm that the selected modules appear. A payment receipt on its own does not prove that the registration form was submitted or that every selected module was accepted."
        ),
        paymentGuide = "STUDY-FEE PAYMENT: first complete the module selection and fee quotation process. The amount payable is determined by the student's modules, fee rules, additional charges and any existing balance; do not use another student's quotation or a fixed amount from an old year. UNISA states that the minimum registration payment can include the current balance owing on the student account. After submitting the registration, pay the amount and by the deadline shown in the official quotation/instructions. Use the study-fee allocation reference: your 8-digit student number, one space, then 5400374721. Example only: 12345678 5400374721. Keep the bank receipt and check that the payment is allocated to the correct student account. UNISA indicates that correctly referenced deposits can take 2–10 working days to be allocated. Continue checking registration status; payment alone does not complete registration.\n\nOFFICIAL DOMESTIC PAYMENT DETAILS (verify on UNISA's live payment page immediately before making a deposit): FNB account name: Unisa Student Deposits; account number: 62799630382; account type: Cheque; branch code: 210554. ABSA account name: Unisa Student Deposit; account number: 4097930634; account type: Cheque. For EFT, UNISA also lists itself as a pre-approved public beneficiary with FNB and ABSA; use the official beneficiary option where available and enter the correct reference. For a cash deposit at an FNB or ABSA branch, tell the teller you are paying UNISA student fees and follow the current deposit-slip instructions. The deposit reference must contain the student's number and the correct allocation code. Do not use the bulk/employer account for an ordinary personal student payment.\n\nAPPLICATION FEE IS DIFFERENT: use allocation code 5370810030, not the study-fee code 5400374721. STUDY FEES use 5400374721. Other charges, such as library or student-card fees, have their own allocation codes. Never guess a code. Use the official UNISA payment page linked from the university website to confirm the latest account and reference details. If paying from outside South Africa, use the international payment method UNISA specifies, such as Flywire or the current international payment instructions, rather than copying domestic EFT details.",
        afterCompletionTitle = "What to expect after submitting your registration and paying",
        afterCompletion = listOf(
            "Save the registration submission confirmation or reference immediately. This confirms that you sent the registration request, but you must still check whether the university has processed and accepted the registration.",
            "Keep the fee quotation and payment receipt together. Compare the amount paid with the minimum payment or amount due shown on your own quotation, and make sure you used the study-fee payment reference rather than the application-fee reference.",
            "Allow the payment to be processed and allocated to your student account. Bank payments and account updates may take time. If the payment does not appear within the processing period stated by UNISA, check the reference and receipt before submitting a payment query. Do not assume that an unreflected payment means you must pay again.",
            "Check your registration status after payment and submission. Look for confirmation that registration has been processed or that you are registered, and read any message explaining outstanding requirements. A fee quotation, payment receipt or saved draft alone is not confirmation of completed registration.",
            "Open the registration record and check every module. Confirm that each module code and title is correct, that the semester or year period is correct, and that no intended module is missing or shown as unsuccessful. If something is wrong, follow the official amendment or query process before its deadline.",
            "Download or save your proof of registration if it is available. This document is useful when confirming your registration to an employer, sponsor or other organisation, and when checking your own module list.",
            "Check your student account after the payment has been allocated. Make sure the payment appears against the correct account and review any remaining balance. A remaining balance does not necessarily mean the payment failed; compare the account transactions with the fee quotation and payment made.",
            "After registration data has been processed, check myModules for the module sites you registered for. A module may not appear immediately. Confirm that you are using the correct student login and allow time for the systems to update before reporting a missing module.",
            "Once the module sites are available, read the announcements and module information, check the learning activities and assessment instructions, and note important dates. Registration does not mean that you have automatically completed any assignment or assessment activity.",
            "Check information about study material and delivery where relevant. Confirm that the contact and delivery details on your student record are correct. Some learning resources may be available electronically even if printed material has not arrived.",
            "If registration is not confirmed, a module is missing, or a payment is not allocated, write down the exact message shown, note the date, and keep screenshots or receipts. Use the appropriate UNISA student-support process and provide your student number and relevant reference when requested.",
            "Keep your proof of registration, fee quotation, payment receipts and any amendment confirmations. These records help resolve later questions about which modules you registered for and what payments were made."
        ),
        linkLabel = "Open the official registration information",
        url = "https://registration.unisa.ac.za/info/"
    ),
    GuideItem(
        title = "3. Use myUnisa and your myLife email",
        introduction = "myUnisa is the main online gateway for UNISA students. It connects students to learning and administrative services. myModules is used for teaching and learning, while myAdmin provides administrative services. myLife is your official UNISA student email account and is an important communication channel.",
        beforeYouStart = "You need your own student number and the UNISA login credentials you claimed or were issued. New students may need to claim their login before they can access the services. Use a private device where possible and make sure your cellphone number is current for any security verification.",
        steps = listOf(
            "Open the exact myUnisa page using the button below. Wait for the official page to load and look for the login or account-claiming options.",
            "If you are a new student and have never activated your UNISA login, select the official Claim UNISA Login option. Follow the instructions and enter your own student number and the other requested verification details.",
            "Complete each step of the account-claiming process. Read the instructions carefully, create or receive your password as directed, and keep it somewhere secure. Do not use another student's login.",
            "If the system asks you to set security or recovery information, use details that you can access and keep them private. Never give your password or one-time PIN to a person claiming that they need it to help you.",
            "If you already have an active account, go to the login area and enter your own student login details. Check the current sign-in instructions on the page because UNISA may update its authentication process.",
            "If you have forgotten your password, use the official forgotten-password or password-reset option. Follow the identity checks and reset instructions. Do not repeatedly guess passwords, as this can cause account access problems.",
            "Once signed in, take a moment to identify the main areas. Use myModules for module sites, learning material, announcements, discussions and assessments. Use myAdmin for administrative information and services that are available to your account.",
            "Open your profile or personal-details area and check the information displayed. Where editing is permitted, correct outdated contact details so that important notices can reach you.",
            "Open myLife email and sign in with your full UNISA student email address and the password required by the current login page. Check your inbox, junk or spam folder and any relevant folders for university messages.",
            "Use your myLife email for official communication with UNISA. When contacting a department, write a clear subject, explain the issue, include your student number where appropriate and attach relevant evidence. Never include your password or one-time PIN.",
            "Check myLife regularly for admission and registration messages, lecturer communication, assessment notices, examination information and results announcements. Do not rely only on SMS or messages from classmates.",
            "When you finish using the portal, sign out, especially on a shared phone or public computer. Close the browser if other people can access the device."
        ),
        importantNotes = listOf(
            "Your myLife email is the official student email channel. Activation can take time after claiming your UNISA login, so follow the current instructions if it is not immediately available.",
            "Do not confuse the myUnisa portal password with a personal email password. Follow the official UNISA sign-in and recovery process.",
            "If login fails, check your student number, password, internet connection and any verification prompt. If the account remains inaccessible, use the official account-support route rather than creating a second identity."
        ),
        linkLabel = "Open the official myUnisa page",
        url = "https://www.unisa.ac.za/sites/myunisa/default/"
    ),
    GuideItem(
        title = "4. Access myModules and your learning material",
        introduction = "myModules is UNISA's online teaching and learning environment, built on Moodle. Your module sites are the online classrooms for your registered modules. Depending on the module, lecturers may use them for announcements, learning resources, discussions, assignment activities, quizzes, feedback and grades.",
        beforeYouStart = "Make sure that you have completed registration and can sign in using your UNISA student account. Use a current browser and a reliable internet connection. If you are using a phone, allow pages and documents enough time to load and download files over Wi-Fi when possible.",
        steps = listOf(
            "Open the exact myModules link below. The page may redirect you to a UNISA or Microsoft sign-in page. This is part of the online login process; check that the address belongs to the official UNISA service.",
            "Choose the student myLife email sign-in option if it is displayed. Enter your full myLife email address, continue, and then enter your UNISA password when requested.",
            "Complete any additional security verification shown on the screen. Depending on the account setup, this may involve an authenticator app, a one-time PIN or a verification by text message or phone call. Never share the code with another person.",
            "Wait for the myModules home page or dashboard to appear. If you are asked to select a role or account, use your student account.",
            "Find the section that lists your modules. Look for the correct module code and title for the current semester or year. Do not rely only on a module's name because similar modules can have different codes.",
            "Open one module at a time. Read the module welcome information and the lecturer's first announcements. These often explain how the module is organised, what resources are available and how assessments will work.",
            "Open the announcements or news area regularly. Read the full message, check its date and note any deadlines or changes. Important instructions may be posted during the semester, so do not assume that the first announcement is the only one.",
            "Look through the module sections, learning units or weekly topics in order. Open the study guide, tutorial letters, lecture notes, readings, videos and other resources provided by the lecturer.",
            "Download the files you need and save them in clearly named folders on your phone or computer. Use a folder for each module and, where helpful, separate folders for tutorial letters, notes, assignments and feedback.",
            "Open downloaded documents to make sure that they are complete and readable. If a PDF will not open, try a PDF reader or download it again. Do not assume a file is saved just because you tapped its link.",
            "Check the assessment or activities area for assignment instructions, due dates, quizzes and other tasks. Read the instructions before starting. Each module can have a different assessment method and submission requirement.",
            "Use discussion forums or messaging tools only where the lecturer has instructed students to do so. Keep communication respectful, relevant and focused on the module.",
            "If a module is missing, first check that your registration for that module has been processed and that you are using the correct student account. Allow for system updates after registration, then sign out and sign in again.",
            "If the module still does not appear, compare the module code on your registration confirmation with the module list. Contact UNISA through the official support channel and provide your student number, module code and registration evidence.",
            "Before leaving, check that any activity you completed was actually saved or submitted. Close the session safely, particularly when using a shared device."
        ),
        importantNotes = listOf(
            "myModules is where students access their module learning sites and, where instructed, submit assignments. The correct assignment activity and submission method are determined by the individual module instructions.",
            "A module may not appear immediately after registration. First confirm that the module is on your registration record before reporting it as missing.",
            "The myExams examination portal is separate from myModules. Follow the examination instructions for the relevant assessment rather than trying to open an exam through the ordinary module page."
        ),
        linkLabel = "Open myModules (Moodle)",
        url = "https://mymodules.dtls.unisa.ac.za/"
    ),
    GuideItem(
        title = "5. Check assignment status and marks",
        introduction = "This section explains how to check the progress of an assignment after you have submitted it. Important: students submit assignments through the relevant myModules (Moodle) module when that is the method specified by the lecturer. The Stratus link in this section is provided for checking assignment information and status; it is not a replacement for the myModules submission activity.",
        beforeYouStart = "Have your student number, module code, assignment number and approximate submission date ready. If you submitted online, keep the submission confirmation, receipt or screenshot. You may need these details if the status is missing or you have to contact UNISA.",
        steps = listOf(
            "If you have not yet submitted the assignment, go to myModules first. Open the correct module, find the assignment activity, read the instructions and submit your work using the method specified there. Complete the final submission step and check for a submission confirmation. Do not use the Stratus status link to upload your assignment.",
            "After submitting, keep the confirmation or receipt. If myModules provides a submission status, check that it shows that the work was submitted rather than saved only as a draft. Record the date and time and keep a copy of the file you submitted.",
            "To check the assignment information on the Stratus page, open the exact link using the button below. Confirm that the page is the UNISA assignment service before entering your details.",
            "Enter the login information requested by the page. Use your own student credentials and follow the on-screen instructions. The fields and wording on this service may change, so read the page rather than relying on a remembered button position.",
            "Once signed in, look for the area that displays your assignment or module information. If the page asks you to select an academic year, module, course or assignment, choose the correct one.",
            "Check the module code carefully. Make sure it matches the module for which you submitted work. If you have several modules with similar names, use the module code from your registration record or myModules site.",
            "Find the correct assignment number. Compare it with the assignment number in your tutorial letter or myModules activity. Do not assume that Assignment 1, 2 or 3 refers to the same task across different modules.",
            "Read the status shown for that assignment. The exact labels may differ between systems. A status indicating that work has been received or submitted means the system has recorded a submission; it does not necessarily mean that the lecturer has marked it.",
            "If the assignment is awaiting marking, note that it is still pending. Check the assignment due date and the marking timeframe communicated by UNISA or your lecturer. Do not interpret a pending status as a failed assignment.",
            "If a mark is displayed, check that it belongs to the correct module and assignment. Read any feedback or marker comments available. If the system provides a marked script or feedback file, open it and save a copy for your records.",
            "Also check the Grades area in the relevant myModules module, where formative assessment marks and feedback may be made available. The Stratus page and the myModules Grades area may serve different purposes, so check the relevant places rather than assuming that one screen contains every result.",
            "If no mark appears, refresh the page or sign out and sign in again. Check the correct module, assignment number and academic period. Then check myModules and your myLife email for announcements about marking or result publication.",
            "If the status says that the assignment was not received, compare it with your myModules submission receipt. Confirm that you completed the final submission step and did not leave the file as a draft. If you have evidence of submission, keep it for your enquiry.",
            "If the assignment remains pending beyond the timeframe communicated by UNISA, or if the status conflicts with your submission receipt, contact the appropriate UNISA assignment support channel. Include your student number, module code, assignment number, submission date and a short description of the problem.",
            "If you believe a displayed mark is incorrect or a feedback file is missing, follow the official query or appeal process for that assessment. Explain the issue clearly and attach relevant evidence. Do not send your password, one-time PIN or unnecessary personal documents.",
            "After checking the result, save the mark and feedback securely. Keep your submission receipt and any correspondence until the assessment query has been resolved."
        ),
        importantNotes = listOf(
            "Submission and marking are two separate stages. A submitted assignment can still be awaiting marking; a mark only becomes available when it has been recorded and released.",
            "The precise Stratus screen labels and available information can change. This guide explains the checking process without promising that every module or status will be displayed in the same way.",
            "For myModules submission help, follow the instructions inside the module and the official UNISA student guide. Never submit the same assignment through an unrelated portal unless UNISA specifically instructs you to do so.",
            "When reporting a missing mark, provide the module code and assignment number. A screenshot or submission receipt can help UNISA investigate."
        ),
        linkLabel = "Check assignment status on Stratus",
        url = "https://stratus.unisa.ac.za/sacdl20/asps/unisa_assignments.asp"
    ),
    GuideItem(
        title = "6. Access examinations through myExams",
        introduction = "The myExams portal helps students navigate to the correct examination or assessment site. UNISA examinations may use college-specific examination portals. The examination portal is not the same as the ordinary myModules learning page, so students must follow the route and instructions published for their assessment.",
        beforeYouStart = "Check your official examination timetable and make sure you know the module code, examination date, start time, duration and assessment format. Read the latest examination announcements and check whether your assessment requires online invigilation or a particular application. Prepare your device, charger, internet connection and required files before the assessment begins.",
        steps = listOf(
            "Open the official myExams link below in your web browser. Use a current browser and a reliable internet connection. UNISA's guidance advises students to use a browser for the myExams portal rather than relying on the myModules mobile app.",
            "Before examination day, check your official examination timetable through the student portal or the channel specified by UNISA. Confirm the module code, date, starting time, duration and any special instructions.",
            "Compare the module code on the timetable with the module for which you intend to write. If you have more than one examination, make a separate note of each date and time so that you do not open the wrong assessment.",
            "On the myExams timetable navigator, find the date of your examination and select it. The portal may show only assessments scheduled within a limited upcoming period, so a module may not appear long before its examination date.",
            "After selecting the date, find the correct module code in the list. Check it carefully before clicking. Selecting the wrong module can take you to a different assessment site.",
            "Click the module link. The portal should direct you to the relevant college examination or assessment site. Wait for the page to load fully.",
            "When the login screen appears, enter the credentials requested by UNISA. Depending on the current portal, this may require your full myLife email address and myUnisa password, or the sign-in method shown on the page.",
            "Complete any security verification requested. Do not share a one-time PIN, password or authenticator approval with another person. If you cannot sign in, use the official password recovery or support route before the examination begins.",
            "Once the examination site opens, locate the module or assessment area. If the site has a module menu or dashboard, select the same module code that appears on your timetable.",
            "Read the examination instructions before opening or starting the assessment. Check the permitted materials, file format, time limit, submission method, academic-integrity declaration and any invigilation requirements.",
            "For a file-based or take-home assessment, open the examination link only when the assessment becomes available. Download the question paper if instructed, save it in a clearly named folder and check that the file opens correctly.",
            "For a quiz or multiple-choice assessment, read each question carefully and follow the on-screen navigation. Check whether answers are saved automatically or whether you must use a save or submit control. Do not close the page before confirming the submission.",
            "For a written or file-upload assessment, prepare your answer in the format required by the instructions. Check that the file is readable, complete, correctly named and within any file-size limit before uploading.",
            "When you are ready to submit, follow the assessment page's final submission process. If an honesty declaration is shown, read it and confirm it only if you agree that your work complies with the declaration.",
            "If the page provides an Add Submission or equivalent control, use it to upload the correct answer file. Wait for the upload to finish, then follow any additional Save changes or Submit assignment step shown by the portal.",
            "Review the uploaded file name and submission status. If the portal allows you to edit or replace a submission before the deadline, check the instructions and confirm that the final version is the one recorded.",
            "Look for a final confirmation, submission receipt or status indicating that the assessment has been submitted. Save a screenshot or receipt where permitted. An uploaded file that has not passed the final submission step may not count as a completed submission.",
            "If the page freezes, the internet disconnects or an upload fails, note the time and take screenshots of the error where possible. Reconnect and follow the official recovery instructions. Contact UNISA immediately through the official examination support channel and keep evidence of the problem.",
            "After submitting, do not continue changing the file or attempt another submission unless the portal permits it and the examination instructions allow it. Keep your confirmation and any relevant communication until the assessment process is complete."
        ),
        importantNotes = listOf(
            "The date and module links shown in myExams depend on the examination timetable and the portal's display window. If your assessment is not listed, recheck the date and official timetable before assuming that it has been cancelled.",
            "Different assessment types can have different instructions. Follow the instructions displayed for your own module and examination; do not assume every assessment uses file upload.",
            "Check proctoring or invigilation requirements in advance. If a specific tool is required, install and test it using UNISA's official instructions before examination day.",
            "Never wait until the last minute to discover that your password, device, browser, camera, microphone or internet connection is not working. Prepare early and keep the official support details available."
        ),
        linkLabel = "Open the official myExams portal",
        url = "https://myexams.unisa.ac.za/"
    ),
    GuideItem("7. Fees and payments","Understand your fee account, payment methods and how to follow up an unallocated payment.","Have your student number and latest fee statement ready. Confirm current amounts and bank details on UNISA's official website.",listOf("Open the official fee-payment page and read the instructions for your student category.","Check your fee quotation or account statement and confirm the amount due.","Use only payment methods and bank details currently published by UNISA.","Enter the exact student number or payment reference required.","Keep proof of payment and allow the stated processing time.","If payment is still missing, contact Student Finance with your proof."),listOf("Never pay into bank details supplied by an unofficial person.","Application fees and tuition fees are different; confirm which applies."),linkLabel="Open UNISA fee payment information",url="https://www.unisa.ac.za/sites/corporate/default/Register-to-study-through-Unisa/Pay-your-study-fees"),
    GuideItem("8. Examination results","Find where UNISA publishes results and what to do if a result is missing or unclear.","Keep your student number and module code available. Check myLife email for official notices.",listOf("Open the official examination-results page.","Follow the current instructions to sign in through myUnisa or the UNISA mobile app.","Select the examination period and module code.","Read remarks and save a copy where permitted.","If a result is missing, confirm that results for the period have been released.","If it remains missing or appears incorrect, contact examination support with your details."),listOf("Use official UNISA channels; do not rely on unofficial messages."),linkLabel="Open official examination results",url="https://www.unisa.ac.za/sites/myunisa/default/Assignments-%26-Examination/Examinations/Examination-results"),
    GuideItem("9. Recognition of Prior Learning (RPL)","RPL assesses relevant prior learning for a specific admission or credit purpose. Approval is not automatic.","Decide whether you seek admission to a qualification or credit for particular modules. These are different routes.",listOf("Read UNISA's official RPL information and FAQs.","Confirm eligibility for the RPL route you need.","Collect evidence such as academic records, workplace evidence, certificates or a portfolio, as required.","Follow the current application instructions and use the correct process.","Explain how your prior learning matches the required outcomes.","Submit the evidence and monitor your official email for the outcome."),listOf("Work experience alone does not guarantee admission or credits.","An RPL decision for one qualification does not automatically apply to another."),linkLabel="Open UNISA RPL information and FAQs",url="https://www.unisa.ac.za/sites/corporate/default/Apply-for-admission/Recognition-of-Prior-Learning-%28RPL%29/RPL-FAQs"),
    GuideItem("10. Academic records and exemptions","Request academic records or enquire about credit recognition and exemptions through the correct official process.","Prepare your student number and identify the record or exemption decision you need.",listOf("Open UNISA's official forms and codes page.","Find the current form or service and read its requirements.","Complete it accurately using your student details.","Attach the official academic documents requested.","Submit through the stated channel and keep confirmation.","Monitor myLife email for follow-up questions.","For exemptions, confirm approved credits in writing."),listOf("An academic record is not an exemption decision.","Similar module names do not guarantee credits."),linkLabel="Open official UNISA forms and codes",url="https://www.unisa.ac.za/sites/corporate/default/Register-to-study-through-Unisa/Forms-%26-codes"),
    GuideItem("11. Re-admission and academic exclusion","If you were excluded, did not meet progression requirements or are returning after a break, check current rules before registering.","Have your latest academic record and student number available.",listOf("Read UNISA's current academic progression and re-admission rules.","Review your academic record and identify outstanding modules or conditions.","Confirm whether you may continue, must apply for re-admission or may appeal.","Use the official process and submit before the deadline.","If an appeal is allowed, follow the instructions and provide supporting evidence.","Monitor myLife email for the decision."),listOf("Registration does not automatically reopen after exclusion or a break.","Only current UNISA rules and a written decision confirm your status."),linkLabel="Read UNISA registration and re-admission FAQs",url="https://www.unisa.ac.za/sites/corporate/default/Register-to-study-through-Unisa/Registration-FAQs"),
    GuideItem("12. Deferment and cancellation","If you need to pause or end your studies, check the official process and possible academic and financial consequences.","Identify whether you want to cancel a module, cancel registration or request deferment.",listOf("Open UNISA's official forms and codes page.","Locate the current cancellation or deferment instructions.","Read conditions, deadlines and possible fee implications.","Complete the correct form with your student details.","Submit through the official channel and keep confirmation.","Check your account and registration status after processing."),listOf("Cancellation dates can affect refunds and outstanding fees.","Wait for confirmation; do not assume a request has been processed."),linkLabel="Open official UNISA forms and codes",url="https://www.unisa.ac.za/sites/corporate/default/Register-to-study-through-Unisa/Forms-%26-codes"),
    GuideItem("13. Graduation and qualification completion","Confirm that every qualification requirement has been met and formally recorded before expecting to graduate.","Review your academic record, outstanding modules and qualification-specific requirements.",listOf("Compare your academic record with the official curriculum.","Check for outstanding modules or practical requirements.","Resolve missing marks or credit queries through official support.","Follow current UNISA completion and graduation notices.","Check myLife email and your student portal for confirmation.","Follow instructions for graduation arrangements and certificates."),listOf("Completing your final examination does not itself confirm that a qualification has been conferred.","Graduation arrangements can change."),linkLabel="Open UNISA student information",url="https://www.unisa.ac.za/sites/myunisa/default/"),
    GuideItem("14. Student support and contacting UNISA","Use official support channels for application, registration, fees, academic, technical and examination queries.","Prepare your student number or application reference, module code and a short explanation.",listOf("Open the official UNISA website and choose the contact route for your query.","Select the correct category, such as applications, registration, fees, myUnisa or examinations.","Explain the issue clearly and include your student number or reference.","Attach only documents needed to resolve the query.","Keep the case number or email confirmation.","When following up, quote the existing case number."),listOf("Use contact details published on official UNISA pages.","Never share your password or one-time PIN."),linkLabel="Open official UNISA website",url="https://www.unisa.ac.za/")

)

@Composable
fun StudentGuideScreen(openExternalLink: (String) -> Unit) {
    var expandedGuideIndex by remember { mutableStateOf<Int?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    val visibleGuideItems = guideItems.filter { item ->
        val q = searchQuery.trim()
        q.isEmpty() || item.title.contains(q, true) || item.introduction.contains(q, true) || item.steps.any { it.contains(q, true) }
    }
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Space.gutter, vertical = Space.md),
        verticalArrangement = Arrangement.spacedBy(Space.md)
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .background(Navy, RoundedCornerShape(Radius.panel))
                .padding(Space.lg),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Space.sm)
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                Text(
                    "YOUR UNISA JOURNEY, STEP BY STEP",
                    color = SoftGold,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "UNISA Student Guide",
                    color = androidx.compose.ui.graphics.Color.White,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "Find the student task you need. Open only that topic to see its instructions and official UNISA link.",
                    color = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.88f),
                    style = MaterialTheme.typography.bodyMedium
                )
            }
            Image(
                painter = painterResource(R.drawable.smh_illustration_assignments),
                contentDescription = null,
                modifier = Modifier.size(88.dp),
                contentScale = ContentScale.Fit
            )
        }
        Column(
            Modifier
                .fillMaxWidth()
                .background(PaleGold, RoundedCornerShape(Radius.card))
                .padding(Space.md),
            verticalArrangement = Arrangement.spacedBy(Space.xs)
        ) {
            Text(
                "How to use this guide",
                color = AccentText,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            Text(
                "The topics below are kept closed to make this page easier to scan. Tap Application, Registration or another topic to open its guide. You can close it again when you are finished.",
                color = Navy,
                style = MaterialTheme.typography.bodySmall
            )
        }
        Text("Quick links", color = Navy, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
            HubButton("Application", { openExternalLink(guideItems[0].url) })
            HubButton("Registration", { openExternalLink(guideItems[1].url) }, variant = HubButtonVariant.Secondary)
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
            HubButton("myUnisa", { openExternalLink(guideItems[2].url) }, variant = HubButtonVariant.Secondary)
            HubButton("myModules", { openExternalLink(guideItems[3].url) }, variant = HubButtonVariant.Secondary)
            HubButton("myExams", { openExternalLink(guideItems[5].url) }, variant = HubButtonVariant.Secondary)
        }
        OutlinedTextField(value = searchQuery, onValueChange = { searchQuery = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Search student topics") }, placeholder = { Text("e.g. fees, RPL, results, re-admission") }, singleLine = true)
        Text(visibleGuideItems.size.toString() + " student topics", color = Muted, style = MaterialTheme.typography.labelMedium)
        visibleGuideItems.forEach { item ->
            val index = guideItems.indexOf(item)
            val isExpanded = expandedGuideIndex == index
            Column(
                Modifier
                    .fillMaxWidth()
                    .background(Surface, RoundedCornerShape(Radius.card))
                    .border(1.dp, if (isExpanded) Gold else Hairline, RoundedCornerShape(Radius.card))
                    .padding(Space.lg),
                verticalArrangement = Arrangement.spacedBy(Space.sm)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(
                            onClickLabel = if (isExpanded) "Close ${item.title}" else "Open ${item.title}",
                            onClick = { expandedGuideIndex = if (isExpanded) null else index }
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Space.md)
                ) {
                    Column(
                        modifier = Modifier
                            .size(42.dp)
                            .background(if (isExpanded) PaleGold else NavyMist, RoundedCornerShape(13.dp)),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            (index + 1).toString(),
                            color = Navy,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            item.title.substringAfter(". "),
                            color = Navy,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            if (isExpanded) "Tap to close this guide" else "Tap to view instructions",
                            color = Muted,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                    Text(
                        if (isExpanded) "−" else "+",
                        color = AccentText,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
                if (isExpanded) {
                    Text(
                        item.introduction,
                        color = Ink,
                        style = MaterialTheme.typography.bodyMedium
                    )
                Text(
                    "Before you start",
                    color = AccentText,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    item.beforeYouStart,
                    color = Muted,
                    style = MaterialTheme.typography.bodySmall
                )
                Text(
                    "Step-by-step instructions",
                    color = AccentText,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                item.steps.forEachIndexed { index, step ->
                    Row(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                        Text(
                            "${index + 1}.",
                            color = AccentText,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            step,
                            color = Ink,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                if (item.examples.isNotEmpty()) {
                    Text(
                        "Practical examples: what to enter and what to check",
                        color = AccentText,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    item.examples.forEach { example ->
                        Row(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                            Text("•", color = AccentText, fontWeight = FontWeight.Bold)
                            Text(
                                example,
                                color = Ink,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
                if (item.paymentGuide.isNotBlank()) {
                    Text(
                        "Fees, bank details and how to pay",
                        color = AccentText,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        item.paymentGuide,
                        color = Ink,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                if (item.afterCompletion.isNotEmpty()) {
                    Text(
                        item.afterCompletionTitle,
                        color = AccentText,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    item.afterCompletion.forEachIndexed { index, instruction ->
                        Row(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                            Text(
                                "${index + 1}.",
                                color = AccentText,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                instruction,
                                color = Ink,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
                Text(
                    "Important things to remember",
                    color = AccentText,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                item.importantNotes.forEach { note ->
                    Row(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                        Text("•", color = AccentText, fontWeight = FontWeight.Bold)
                        Text(
                            note,
                            color = Muted,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                    Spacer(Modifier.height(Space.xxs))
                    HubButton(
                        label = item.linkLabel,
                        onClick = { openExternalLink(item.url) },
                        variant = HubButtonVariant.Secondary
                    )
                }
            }
        }
        Column(
            Modifier
                .fillMaxWidth()
                .background(PaleGold, RoundedCornerShape(Radius.card))
                .padding(Space.md),
            verticalArrangement = Arrangement.spacedBy(Space.xs)
        ) {
            Text(
                "Important student notice",
                color = AccentText,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            Text(
                "UNISA may change application periods, registration dates, fees, portal layouts, assessment methods and support procedures. Always follow the latest instructions displayed on the official UNISA website and in your myLife email. If a screen looks different from the description here, read the current on-screen instructions before continuing. Student Module Hub is an independent student-support app and is not an official UNISA publication.",
                color = Navy,
                style = MaterialTheme.typography.bodySmall
            )
        }
        Spacer(Modifier.height(Space.xxl))
    }
}
