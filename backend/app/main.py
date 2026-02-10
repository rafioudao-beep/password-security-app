from flask import Flask, jsonify, request, Response, json
from app.services.generator import generate_password
from app.services.analyzer import check_password_strength

app = Flask(__name__)

@app.route('/generate', methods=['POST'])
def generate():
    data = request.get_json()
    length = data.get('length', 12)
    password = generate_password(length)
    return jsonify({'password': password})
    

@app.route('/analyze', methods=['POST'])
def analyze():
    data = request.get_json()
    password = data.get('password', '')
    result = check_password_strength(password)
    
    return Response(
        json.dumps(result, ensure_ascii=False),
        content_type='application/json; charset=utf-8'
    )


if __name__ == '__main__':
    app.run(debug=True)