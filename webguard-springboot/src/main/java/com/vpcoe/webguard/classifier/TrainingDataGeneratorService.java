package com.vpcoe.webguard.classifier;

import org.springframework.stereotype.Service;

/**
 * Generates varied training text examples for document categories.
 * Used to seed the Bayesian layer with diverse vocabulary, improving
 * its ability to handle real-world document variations.
 */
@Service
public class TrainingDataGeneratorService {

    /**
     * Generate a realistic bank statement text for the given bank and currency.
     */
    public String generateBankingStatement(String bankName, String currency) {
        return bankName + " — Account Statement\n" +
            "Account Number: 1234567890\n" +
            "Statement Period: January 1 - January 31, 2026\n" +
            "Account Holder: John Michael Doe\n\n" +
            "Account Summary:\n" +
            "Opening Balance: " + currency + "5,432.10\n" +
            "Total Credits:   " + currency + "3,200.00\n" +
            "Total Debits:    " + currency + "1,845.60\n" +
            "Closing Balance: " + currency + "6,786.50\n" +
            "Available Balance: " + currency + "6,786.50\n" +
            "Minimum Balance Required: " + currency + "500.00\n\n" +
            "Transaction History:\n" +
            "Date        Description                  Debit        Credit       Balance\n" +
            "01 Jan 2026 Opening Balance                                        " + currency + "5,432.10\n" +
            "03 Jan 2026 Direct Deposit - Salary                 " + currency + "3,200.00  " + currency + "8,632.10\n" +
            "05 Jan 2026 ATM Withdrawal               " + currency + "200.00               " + currency + "8,432.10\n" +
            "10 Jan 2026 Supermarket Purchase          " + currency + "145.60               " + currency + "8,286.50\n" +
            "15 Jan 2026 Utility Bill - Electric       " + currency + "120.00               " + currency + "8,166.50\n" +
            "20 Jan 2026 Online Transfer - Rent        " + currency + "1,380.00              " + currency + "6,786.50\n" +
            "31 Jan 2026 Closing Balance                                        " + currency + "6,786.50\n\n" +
            "Overdraft Facility: " + currency + "1,000.00\n" +
            "Sort Code: 20-30-40\n" +
            "IBAN: GB29NWBK60161331926819\n" +
            "Account Type: Current Account\n" +
            "Thank you for banking with " + bankName + ".\n";
    }

    /**
     * Generate passport text for a given country.
     */
    public String generatePassport(String country, String countryCode) {
        return country.toUpperCase() + "\n" +
            "PASSPORT\n" +
            "Type: P\n" +
            "Country Code: " + countryCode + "\n" +
            "Surname: DOE\n" +
            "Given Names: JOHN MICHAEL\n" +
            "Nationality: " + country + "\n" +
            "Date of Birth: 15 JAN 1985\n" +
            "Place of Birth: CAPITAL CITY, " + countryCode + "\n" +
            "Sex: M\n" +
            "Date of Issue: 20 MAR 2020\n" +
            "Date of Expiry: 19 MAR 2030\n" +
            "Passport No: " + countryCode + "1234567\n" +
            "Personal No: 123456789\n" +
            "Authority: PASSPORT OFFICE\n" +
            "Machine Readable Zone:\n" +
            "P<" + countryCode + "DOE<<JOHN<MICHAEL<<<<<<<<<<<<<<<<<<<<<<<<\n" +
            countryCode + "12345671" + countryCode + "8501154M3003196<<<<<<<<<<<<<<<6\n";
    }

    /**
     * Generate a W-2 Wage and Tax Statement.
     */
    public String generateW2Form(String employerName, String ein, int taxYear) {
        return "W-2 Wage and Tax Statement\n" +
            "Tax Year: " + taxYear + "\n\n" +
            "Employer:\n" +
            "  Name: " + employerName + "\n" +
            "  EIN: " + ein + "\n" +
            "  Address: 100 Corporate Drive, Suite 200, New York, NY 10001\n\n" +
            "Employee:\n" +
            "  Name: Jane Smith\n" +
            "  SSN: XXX-XX-5678\n" +
            "  Address: 456 Elm Street, Springfield, IL 62701\n\n" +
            "Box 1 - Wages, Tips, Other Compensation: $85,000.00\n" +
            "Box 2 - Federal Income Tax Withheld: $14,200.00\n" +
            "Box 3 - Social Security Wages: $85,000.00\n" +
            "Box 4 - Social Security Tax Withheld: $5,270.00\n" +
            "Box 5 - Medicare Wages and Tips: $85,000.00\n" +
            "Box 6 - Medicare Tax Withheld: $1,232.50\n" +
            "Box 12a - Code D - 401(k) Contributions: $5,500.00\n" +
            "Box 13 - Statutory Employee: No\n" +
            "Box 15 - State: IL  Employer State ID: " + ein + "\n" +
            "Box 16 - State Wages, Tips, etc.: $85,000.00\n" +
            "Box 17 - State Income Tax: $4,675.00\n" +
            "This form is required for federal tax return filing.\n";
    }

    /**
     * Generate a 1040 tax return.
     */
    public String generateTaxReturn(int taxYear, String filingStatus) {
        return "U.S. Individual Income Tax Return — Form 1040\n" +
            "Tax Year: " + taxYear + "\n\n" +
            "Filing Status: " + filingStatus + "\n\n" +
            "Taxpayer: John M. Doe\n" +
            "SSN: XXX-XX-1234\n" +
            "Spouse (if applicable): —\n\n" +
            "Income:\n" +
            "  Wages, Salaries, Tips (W-2): $95,000.00\n" +
            "  Interest Income:              $450.00\n" +
            "  Dividend Income:              $1,200.00\n" +
            "  Total Income:                $96,650.00\n\n" +
            "Adjustments:\n" +
            "  Student Loan Interest:        $2,500.00\n" +
            "  Adjusted Gross Income:       $94,150.00\n\n" +
            "Deductions:\n" +
            "  Standard Deduction (" + filingStatus + "): $13,850.00\n" +
            "  Qualified Business Income:   $0.00\n" +
            "  Taxable Income:              $80,300.00\n\n" +
            "Tax and Credits:\n" +
            "  Total Tax:                   $13,560.00\n" +
            "  Child Tax Credit:            $2,000.00\n" +
            "  Other Credits:               $0.00\n" +
            "  Tax After Credits:           $11,560.00\n\n" +
            "Payments:\n" +
            "  Federal Tax Withheld (W-2): $14,200.00\n" +
            "  Estimated Tax Payments:      $0.00\n\n" +
            "Refund / Amount Owed:\n" +
            "  Overpayment / Refund Amount: $2,640.00\n" +
            "  Amount You Owe:              $0.00\n\n" +
            "Filed with the Internal Revenue Service\n";
    }

    /**
     * Generate a KYC document.
     */
    public String generateKycDocument(String customerName, String riskRating) {
        return "KNOW YOUR CUSTOMER (KYC) VERIFICATION FORM\n\n" +
            "Customer Identification Program\n" +
            "Date of Verification: 15 March 2026\n" +
            "Verification Officer: Compliance Team\n\n" +
            "Personal Information:\n" +
            "  Full Legal Name: " + customerName + "\n" +
            "  Date of Birth: 10 June 1985\n" +
            "  Nationality: United States\n" +
            "  ID Type: Passport\n" +
            "  ID Number: A98765432\n" +
            "  Address: 789 Oak Lane, Chicago, IL 60601\n" +
            "  Proof of Address: Utility Bill (verified)\n\n" +
            "Risk Assessment:\n" +
            "  Risk Rating: " + riskRating + "\n" +
            "  Politically Exposed Person (PEP): No\n" +
            "  PEP Check Date: 15 March 2026\n" +
            "  Sanctions Screening: Passed\n" +
            "  AML Check: Completed\n" +
            "  Anti-Money Laundering Status: Clear\n\n" +
            "Financial Profile:\n" +
            "  Source of Funds: Employment income and investments\n" +
            "  Beneficial Owner: Self\n" +
            "  Purpose of Account: Personal banking\n\n" +
            "Enhanced Due Diligence Required: " + (riskRating.equalsIgnoreCase("HIGH") ? "Yes" : "No") + "\n" +
            "Compliance Officer Approval: Pending\n" +
            "Next Review Date: 15 March 2027\n";
    }

    /**
     * Generate a loan application.
     */
    public String generateLoanApplication(String applicantName, String loanType, double amount) {
        return "LOAN APPLICATION FORM\n\n" +
            "Loan Type: " + loanType + " Loan\n" +
            "Loan Amount Requested: $" + String.format("%,.2f", amount) + "\n" +
            "Loan Purpose: " + loanType + "\n" +
            "Loan Term: 60 months\n\n" +
            "Applicant Information:\n" +
            "  Name: " + applicantName + "\n" +
            "  SSN: XXX-XX-8765\n" +
            "  Date of Birth: 22 August 1980\n" +
            "  Address: 321 Pine Avenue, Austin, TX 78701\n\n" +
            "Employment Information:\n" +
            "  Employment Status: Full-Time Employed\n" +
            "  Employer: Austin Tech Solutions Inc.\n" +
            "  Monthly Gross Income: $7,500.00\n" +
            "  Years Employed: 5\n\n" +
            "Financial Information:\n" +
            "  Credit Score: 725\n" +
            "  Existing Monthly Debt Payments: $850.00\n" +
            "  Debt-to-Income Ratio (DTI): 11.3%\n" +
            "  Collateral: N/A\n" +
            "  Annual Percentage Rate (APR): 7.99%\n\n" +
            "Repayment Schedule:\n" +
            "  Monthly Payment: $" + String.format("%.2f", amount / 60 * 1.07) + "\n" +
            "  First Payment Due: 01 June 2026\n\n" +
            "By signing below, applicant certifies that all information is accurate.\n" +
            "Signature: ________________________  Date: ________________\n";
    }

    /**
     * Generate an account opening form.
     */
    public String generateAccountOpening(String bankName, String accountType) {
        return bankName + " — NEW ACCOUNT OPENING APPLICATION\n\n" +
            "Account Type: " + accountType + " Account\n" +
            "Date: 10 April 2026\n\n" +
            "Personal Details:\n" +
            "  Full Name: Maria Rodriguez\n" +
            "  Date of Birth: 14 March 1992\n" +
            "  SSN: XXX-XX-3456\n" +
            "  ID Type: Driver's License\n" +
            "  Address: 55 Willow Court, Miami, FL 33101\n\n" +
            "Account Details:\n" +
            "  Account Type: " + accountType + "\n" +
            "  Initial Deposit: $500.00\n" +
            "  Currency: USD\n\n" +
            "Features:\n" +
            "  Overdraft Protection: Yes\n" +
            "  Online Banking: Yes\n" +
            "  Debit Card: Yes\n" +
            "  Paperless Statements: Yes\n\n" +
            "Beneficiary Designation:\n" +
            "  Beneficiary Name: Carlos Rodriguez (Spouse)\n" +
            "  Relationship: Spouse\n\n" +
            "Signature Card Acknowledgement:\n" +
            "  I agree to the terms and conditions.\n" +
            "Signature: ________________________  Date: 10 April 2026\n";
    }

    /**
     * Generate a mortgage application.
     */
    public String generateMortgageApplication(String applicantName, String propertyAddress, double loanAmount) {
        double propertyValue = loanAmount / 0.80;
        double ltv = (loanAmount / propertyValue) * 100;
        return "RESIDENTIAL MORTGAGE LOAN APPLICATION\n\n" +
            "Application Date: 20 January 2026\n" +
            "Loan Amount: $" + String.format("%,.2f", loanAmount) + "\n" +
            "Loan Purpose: Purchase\n" +
            "Property Type: Single Family Residence\n" +
            "Property Address: " + propertyAddress + "\n" +
            "Appraised Value: $" + String.format("%,.2f", propertyValue) + "\n" +
            "Loan-to-Value Ratio: " + String.format("%.0f", ltv) + "%\n" +
            "Down Payment: $" + String.format("%,.2f", propertyValue - loanAmount) + "\n\n" +
            "Borrower Information:\n" +
            "  Name: " + applicantName + "\n" +
            "  SSN: XXX-XX-5678\n" +
            "  Annual Income: $120,000.00\n" +
            "  Employment: Software Engineer (6 years)\n\n" +
            "Loan Terms:\n" +
            "  Interest Rate: 6.75% Fixed Rate\n" +
            "  Loan Term: 30 years\n" +
            "  Monthly Payment: $" + String.format("%.2f", loanAmount * 0.0065) + "\n" +
            "  Escrow: Yes (taxes + insurance)\n\n" +
            "Required Insurance and Taxes:\n" +
            "  Title Insurance: Required\n" +
            "  Homeowners Insurance: $1,400/year\n" +
            "  Property Tax: $5,500/year\n" +
            "  Deed of Trust: Yes\n\n" +
            "This mortgage application is subject to credit approval and appraisal.\n";
    }

    /**
     * Generate an investment/brokerage statement.
     */
    public String generateInvestmentStatement(String brokerageName, String accountNumber, double totalValue) {
        return brokerageName + " — BROKERAGE ACCOUNT STATEMENT\n\n" +
            "Account: " + accountNumber + "\n" +
            "Statement Period: January 1-31, 2026\n\n" +
            "Portfolio Summary:\n" +
            "  Beginning Total Value:  $" + String.format("%,.2f", totalValue * 0.97) + "\n" +
            "  Ending Total Value:     $" + String.format("%,.2f", totalValue) + "\n" +
            "  Change in Value:        $" + String.format("%,.2f", totalValue * 0.03) + "\n" +
            "  Unrealized Gains:       $" + String.format("%,.2f", totalValue * 0.12) + "\n" +
            "  Realized Gains:         $" + String.format("%,.2f", totalValue * 0.02) + "\n" +
            "  Dividends Received:     $450.00\n" +
            "  Dividend Reinvestment:  Yes\n\n" +
            "Holdings:\n" +
            "  AAPL  Apple Inc             50 shares  $178.50  Market Value: $8,925.00  Cost Basis: $7,500.00\n" +
            "  MSFT  Microsoft Corp        30 shares  $415.00  Market Value: $12,450.00 Cost Basis: $9,000.00\n" +
            "  VTI   Vanguard Total Stock 100 shares  $240.00  Market Value: $24,000.00 Cost Basis: $20,000.00\n" +
            "  BND   Vanguard Bond Index   50 shares   $74.50  Market Value:  $3,725.00 Cost Basis: $3,800.00\n\n" +
            "Asset Allocation:\n" +
            "  Equities (Stocks/ETF):  85%\n" +
            "  Fixed Income (Bonds):   10%\n" +
            "  Cash:                    5%\n\n" +
            "Investment Portfolio Market Value: $" + String.format("%,.2f", totalValue) + "\n" +
            "Mutual Funds Value: $0.00\n" +
            "Securities held at " + brokerageName + " are protected by SIPC.\n";
    }

    /**
     * Generate a government ID (driver's license) text.
     */
    public String generateDriverLicense(String state, String licenseNumber, String holderName) {
        return "DRIVER LICENSE\n" +
            "State of " + state + "\n" +
            "License Number: " + licenseNumber + "\n" +
            "Class: D\n" +
            "Name: " + holderName.toUpperCase() + "\n" +
            "Address: 100 Main Street, " + state + " 00001\n" +
            "Date of Birth: 01/15/1985\n" +
            "Issue Date: 03/20/2022\n" +
            "Expiry Date: 01/15/2027\n" +
            "Sex: M\n" +
            "Height: 5-11\n" +
            "Eye Color: BRN\n" +
            "Hair Color: BLK\n" +
            "Weight: 175 lbs\n" +
            "Restrictions: None\n" +
            "Endorsements: None\n" +
            "Vehicle Class: D — Non-Commercial\n" +
            "National Identity Number: " + licenseNumber + "\n" +
            "This driver license is an official government identity card.\n";
    }
}
