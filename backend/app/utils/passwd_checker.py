                    #  --- Pénalités ---

import re
from pathlib import Path

# Repétitions 
def has_repetition(password, repeat_len = 4) -> bool:
    pattern = r'(.)\1{' + str(repeat_len - 1) + r',}'
    return re.search(pattern, password) is not None
    
    
    
# Séquences
def has_sequence(password, seq_len = 4) -> bool:
    password = password.lower()
    
    sequences = [
        'abcdefghijklmnopqrstuvwxyz',
        '0123456789'
    ]
    
    for seq in sequences:
        for i in range(len(seq) - seq_len + 1):
            part = seq[i:i+seq_len]
            if part in password:
                return True
    return False



# Mots de passe communs

BASE_DIR = Path(__file__).resolve().parent.parent
filepath= BASE_DIR / 'data'/'commonpassword.txt'

def load_common_passwords() -> set:
    with open(filepath, 'r', encoding='utf-8') as f:
        return set(line.strip().lower() for line in f)
    
    
def is_common_password(password) -> bool:
    COMMON_PASSWORDS = load_common_passwords()
    pwd = password.lower()
    return any(common in pwd for common in COMMON_PASSWORDS)



