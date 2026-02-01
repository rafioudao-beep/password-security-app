# recupere en input un password
# verifie sa robustesse selon des criteres
# retourne un score de robustesse et des recommandations

import re
import string

def check_password_strength(password: str) -> dict:
    score = 0
    feedback = []
    
    
    # Longueur
    length = len(password)
    
    if length >= 12:
        score += 30
        
    elif length >= 8:
        score += 15
        feedback.append("Longueur du mot de passe acceptable, mais vous pouvez faire plus long.")
    
    else:
        feedback.append("Mot de passe trop court.")



    # Majuscule
    if re.search(r'[A-Z]', password):
        score += 15
    else:
        feedback.append("Au moins une lettre majuscule requise.")  
        
    
    # Minuscule
    if re.search(r'[a-z]', password):
        score += 15
    else:
        feedback.append("Au moins une lettre minuscule requise.")
        
    
    # Chiffre
    if re.search(r'\d', password):
        score += 20
    else: 
        feedback.append("Au moins un chiffre requis.")
        
    
    # Caractere special
    if any(c in string.punctuation for c in password):
        score += 20
    else:
        feedback.append("Au moins un caractère spécial requis.")
        
    
    
    # Pénalités
    
    
    # Evaluer la robustesse
    if score < 40:
        level = "Faible"
    elif score < 70:
        level = "Moyen"
    else:
        level = "Fort"
                                                       

    return {
        "score": score,
        "level":  level,
        "feedback": feedback
    }   
    
    
    
print(check_password_strength("Test123"))    
    
print(check_password_strength("weakpass"))
print(check_password_strength("StrongPass1!"))